# 평택 탄소중립 플랫폼 · 리워드 및 GIS

탄소·에너지·시설 데이터를 수집하고 집계하는 API와, 시민 활동 리워드를 외부 포인트 서비스에 연결하는 백엔드입니다.

**직접 개발한 `reward`, `send_reward`, `carbon-neutral-platform-api` 세 모듈을 담았습니다.** 활동 수신과 중복 처리, 외부 적립 결과의 동기 반환, 재시도와 이력 관리, 탄소·에너지 지표 조회 및 원천 데이터 수집 로직을 구현했습니다.

## 핵심 문제 해결

### 동일 활동의 동시 처리 방지

활동 식별자와 DB 잠금을 이용해 중복 접수·동시 송신을 구분합니다. 최초 요청을 보존하고 일시 장애만 재시도해 외부 적립 연계의 안정성을 높이는 구조를 구현했습니다.

```mermaid
flowchart LR
    A["활동 수신"] --> B["중복 판정"]
    B --> C["활동별 잠금"]
    C --> D["외부 송신"]
    D --> E{"응답 판정"}
    E -->|"일시 장애"| F["제한 재시도"]
    E -->|"성공·영구 오류"| G["결과 기록"]
```

### 일시적 조회 실패와 실제 미수신 구분

장비 상태 조회가 한 번 실패했다고 정상 장비까지 미수신으로 바뀌지 않도록 마지막 성공 수신값을 유지하고, 경과 시간에 따라 상태를 판정하는 방식으로 개선했습니다. 수거 장비 위치와 상태를 지도에서 조회하는 화면도 연계했습니다.

**2026.12 코드 갱신** — 실제 개발 원본의 최근 수거 장비 상태 조회 변경분을 선별 반영했습니다. 외부 연결 헤더·경로와 운영 DB 식별자는 공개용 대체값으로 변경했습니다.

- [PetlangRobotService.java](modules/carbon-neutral-platform-api/src/main/java/com/pyeongtaek/carbon/service/PetlangRobotService.java) — 공유 캐시 15초, `tryLock()`, 마지막 시도·성공 시각 분리, 5분 수신 유예
- [FacilityController.java](modules/carbon-neutral-platform-api/src/main/java/com/pyeongtaek/carbon/controller/FacilityController.java) — 등록 장비 목록과 수집 범위 분리, 로봇 상태 API
- [PetlangRobot.java](modules/carbon-neutral-platform-api/src/main/java/com/pyeongtaek/carbon/entity/petlang/PetlangRobot.java) · [Repository](modules/carbon-neutral-platform-api/src/main/java/com/pyeongtaek/carbon/repository/petlang/PetlangRobotRepository.java) — 장비별 마지막 상태 저장

```mermaid
flowchart LR
    A[화면 조회] --> B{공유 캐시 확인}
    B -->|유효| E[마지막 성공값]
    B -->|갱신 필요| C[단일 갱신 잠금]
    C --> D{외부 조회}
    D -->|성공| F[장비별 상태 갱신]
    D -->|실패| E
    F --> G[수신 상태·마지막 위치 표시]
    E --> G
```

전체 운영 브랜치 동기화가 아닌 공개 가능 소스의 선별 반영입니다.

### 이동하는 장비의 마커와 팝업 유지

React Query로 15초마다 상태를 조회합니다. Cesium 데이터소스는 장비 식별자 목록이 달라질 때만 다시 만들고, 좌표 변경에서는 기존 Entity의 위치만 갱신합니다. Zustand의 선택 상태와 마지막 위치 표시를 연동합니다.

```mermaid
flowchart LR
  A[15초 상태 조회] --> B{장비 구성 변경?}
  B -->|변경| C[데이터소스 재구성]
  B -->|동일| D[기존 Entity 위치 갱신]
  C --> E[마커·선택 상태]
  D --> E
  E --> F[상태 및 마지막 위치 팝업]
```

- [프론트엔드 원본 선별본](modules/carbon-neutral-platform-frontend) — API hook, Zustand store, 시설 선택, 지도 범례·상태 팝업, MapView 원본 코드 발췌
- [RewardSendService.java](modules/send_reward/src/main/java/com/pyeongtaek/sendreward/service/RewardSendService.java) — 연계 대상 판정 및 미연계 요청의 외부 송신 생략
- [RewardSendIntegrationTest.java](modules/send_reward/src/test/java/com/pyeongtaek/sendreward/service/RewardSendIntegrationTest.java) — 실제 송신/미연계 결과 분리 검증 코드

미연계 요청에서 반환하는 226은 수신측 반복 전송 방지를 위한 응답이며 실제 포인트 적립 완료를 의미하지 않습니다.

## 모듈 구성

| 모듈 | 역할 | 주요 구현 |
| --- | --- | --- |
| [reward](modules/reward) | 리워드 연계 수신 | JWT 인증, 입력 검증, 활동 저장, 중복 요청 판정, 수신 이력, 적립 결과 반환 |
| [send_reward](modules/send_reward) | 외부 포인트 적립 | 인증 토큰 캐시, 건별 동기 송신, 오류별 재시도, 동시 처리 제한, 요청·응답 이력 |
| [carbon-neutral-platform-api](modules/carbon-neutral-platform-api) | 탄소중립 통합 API | 건물·태양광·자원순환·IoT 데이터 수집, 탄소·에너지 지표, 시설·시민참여 통계, 수신 상태 모니터링 |

## 담당 개발 범위

- 리워드 수신 API와 외부 적립 서비스 사이의 요청·응답 흐름 설계 및 구현
- 중복 요청, 동시 수신, 부분 실패와 재시도에 대한 처리
- 활동 데이터와 수신·송신 이력의 저장 구조 및 트랜잭션 처리
- 건물 에너지 소비, 태양광 발전, 자원순환 등의 원천 데이터 수집·이력 보충·집계
- 탄소 배출·감축 지표, 시민 참여 통계와 데이터 수신 상태를 제공하는 조회 API
- 단위 테스트와 외부 응답 mock, 로컬 DB 통합 테스트 코드 작성

## 리워드 처리 흐름

```mermaid
flowchart LR
    A[활동 제공 서비스] --> B[reward: 인증·검증]
    B --> C[(활동·수신 이력)]
    B --> D[send_reward: 건별 적립]
    D --> E[외부 포인트 서비스]
    D --> F[(시도별 송신 이력)]
    E --> D
    D --> B
    B --> A
```

### 중복 요청과 재시도

`rewId + actId` 조합으로 활동을 구분합니다. 같은 키에 같은 내용이 들어오면 기존 결과를 반환하거나 남은 시도를 이어가고, 내용이 다르면 충돌로 처리합니다.

송신 시 최초 요청의 내용과 시각을 보관해 재사용합니다. 네트워크·일시적 서버 장애는 최초 요청을 포함해 최대 3회 시도하고, 명확한 거절은 종료합니다. 성공한 활동과 종료된 요청을 다시 적립하지 않도록 상태와 이력을 함께 확인합니다.

### 결과와 이력

현재 구현은 외부 HTTP 200·226 응답을 성공으로 판정합니다. 수신 응답에는 최종 처리 상태를 전달하고, 송신 시도 전후의 이력은 별도로 남깁니다. 응답 판정과 실제 외부 서비스의 정산 결과는 구분되므로, 운영 연동에는 해당 서비스의 계약과 검증 환경이 필요합니다.

## 탄소중립 API

- 건물 에너지 사용량과 태양광 발전량의 시간·일·월 단위 조회 및 집계
- 배출·감축 지표 계산과 단위 변환, 누락 구간과 부분 수신 상태 처리
- PET 수거 등 자원순환 데이터 수집 및 통계
- IoT 시설·장비 데이터 수집과 미수신·오류 상태 구분
- 시민 참여 수와 적립 포인트 집계에서 재시도로 인한 중복 계산 방지
- 수목 흡수량 갱신의 대상 DB 확인, 트랜잭션 및 변경 검증

## 기술 구성

| 구분 | 사용 기술 |
| --- | --- |
| 언어·프레임워크 | Java 17, Spring Boot 3.3.0 |
| 데이터 접근 | PostgreSQL, Spring Data JPA, JDBC, Hibernate |
| 외부 연계 | Spring HTTP 클라이언트, 인증 토큰 관리 |
| 인증·문서 | Spring Security, JWT, springdoc-openapi |
| 빌드·테스트 | Gradle 8.10, JUnit 5, Mockito, Spring Boot Test |

## 폴더 구조

```text
.
├── README.md
├── docs/
│   ├── SOURCE_SCOPE.md
│   └── LOCAL_SETUP.md
└── modules/
    ├── reward/
    │   ├── config/.env.example
    │   ├── db/schema.sql
    │   └── src/{main,test}/
    ├── send_reward/
    │   ├── config/.env.example
    │   ├── db/schema.sql
    │   └── src/{main,test}/
    └── carbon-neutral-platform-api/
        ├── config/.env.example
        └── src/{main,test}/
```

## 로컬 환경

Java 17과 Gradle 8.10을 준비하고, 각 모듈의 `config/.env.example`을 참고해 실행 환경변수를 설정합니다. 예제 파일은 자동으로 읽히지 않습니다. 계정·비밀번호·키는 기본값을 제공하지 않으며 테스트 전용 값을 직접 주입합니다.

각 모듈 폴더에서 다음 명령을 사용할 수 있습니다.

```sh
gradle test
gradle bootJar
```

리워드 테스트 DB는 `reward/db/schema.sql` 이후 `send_reward/db/schema.sql` 순서로 구성합니다. 기본 코드 데이터와 시민 활동 데이터는 포함하지 않습니다. 탄소 API의 추가 테이블 DDL은 제공하지만, 전체 원천 DB 스키마와 데이터는 별도로 준비해야 합니다.

상세 사항은 [로컬 구성 안내](docs/LOCAL_SETUP.md)를 참고하세요. Java 빌드와 애플리케이션 테스트는 이번 로컬 준비 환경에서 실행하지 않았습니다.

## 공개 범위

운영 설정·인증정보·실데이터·운영 점검 기록·배포 자동화·Git 이력은 포함하지 않았습니다. 외부 주소는 로컬 예제 주소로 바꾸고, 테스트의 식별자는 가상 값으로 정리했습니다.

이 저장소는 **세 백엔드 모듈의 소스·테스트와 선별한 프론트엔드 원본**을 제공합니다. 프론트엔드는 완전한 빌드 패키지가 아니며, 운영 지도 키·좌표·이미지 자산과 전체 MapView는 포함하지 않습니다.

원본 서비스와의 차이 및 실행 제한은 [소스 범위](docs/SOURCE_SCOPE.md)에 정리했습니다. 별도 라이선스는 부여하지 않았습니다.

## 추가 코드 사례: 수집 데이터 보호

[G1BuildingSyncService.java](modules/carbon-neutral-platform-api/src/main/java/com/pyeongtaek/carbon/service/G1BuildingSyncService.java)의 실제 개발 브랜치 변경을 반영했습니다. 페이지 조회 상한으로 끝없이 반복되는 요청을 방지하고, 빈 응답 또는 대상 지역이 없는 응답으로 기존 단지·발전소 데이터를 교체하지 않습니다. 기존 읽기 전용 검토 설정은 유지합니다.

## 추가 코드 사례: 데이터 상태 판정

[DeviceHealthService.java](modules/carbon-neutral-platform-api/src/main/java/com/pyeongtaek/carbon/service/DeviceHealthService.java) — 정상·오류·미수신을 저장된 실적과 상태로 구분합니다. 수거기 상태표의 마지막 갱신 시각 대신 수량이 있는 마지막 실적을 사용하고, 데이터 수집 실패는 미수신 사유 설명에만 반영합니다. 홈 요약과 모니터링 히트맵은 같은 장비 목록을 사용합니다.

[DeviceHealthServiceTest.java](modules/carbon-neutral-platform-api/src/test/java/com/pyeongtaek/carbon/service/DeviceHealthServiceTest.java) — 최신 원본 테스트에는 수거 실적 조회 기준, 저장값 보존, 요약 집계 일치, 날짜 범위 검증이 포함되어 있습니다. 테스트 식별자는 가상 값입니다.

```mermaid
flowchart LR
    A[저장된 수거 실적] --> B[수량이 있는 마지막 일자]
    B --> C{수신 기록 존재 및 기간 유효?}
    C -->|아니오| D[미수신]
    C -->|예| E{오류 상태?}
    E -->|예| F[오류]
    E -->|아니오| G[정상]
    D --> H[동일 장비 목록으로 요약·히트맵]
    F --> H
    G --> H
```

### 수집 요청 대기 제한과 시설 목록 분리

- [PetlangSyncService.java](modules/carbon-neutral-platform-api/src/main/java/com/pyeongtaek/carbon/service/PetlangSyncService.java) — 최신 원본의 HTTP 연결 및 읽기 타임아웃 적용. 기존 공개용 읽기 전용 시작 설정은 유지합니다.
- [G3FacilityVisibilityTest.java](modules/carbon-neutral-platform-api/src/test/java/com/pyeongtaek/carbon/service/G3FacilityVisibilityTest.java) — 수집 대상이 아닌 등록 장비도 모델별 표시 목록에는 포함되는지, 미분류 모델은 제외되는지 검증합니다. 이미 반영된 최신 FacilityController와 맞추기 위해 원본 테스트의 생성자 mock 인자만 추가했습니다.

### 동일 상태 목록을 히트맵·지도·리소스 목록에 연결

[MonitoringPage.tsx](modules/carbon-neutral-platform-frontend/src/pages/MonitoringPage.tsx)에서 조회 기간을 검증하고 선택한 히트맵의 행·열에 따라 상태와 장비 종류를 필터링합니다. [MonitoringMap.tsx](modules/carbon-neutral-platform-frontend/src/components/monitoring/MonitoringMap.tsx)는 같은 필터 결과를 위치 마커로 표시하고, [MonitoringResourceList.tsx](modules/carbon-neutral-platform-frontend/src/components/monitoring/list/MonitoringResourceList.tsx)의 선택·정렬과 페이지 이동을 연동합니다.

```mermaid
flowchart LR
  A[상태 판정 조회 API] --> B[히트맵 셀 선택]
  B --> C[종류·상태 필터]
  C --> D[정렬·페이지 목록]
  C --> E[지도 마커]
  D <--> F[공유 선택 상태]
  E <--> F
```

실제 최신 화면의 원본 선별본이며 운영 지도 데이터 및 전체 UI 의존성은 포함하지 않습니다.
