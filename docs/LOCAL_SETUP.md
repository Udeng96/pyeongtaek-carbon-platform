# 로컬 구성

## 공통

Java 17과 설치된 Gradle 8.10을 사용합니다. 원본 wrapper JAR는 포함하지 않아 `gradlew`만으로 빌드할 수 없습니다. 모듈은 각각 독립적인 Gradle 프로젝트입니다.

각 모듈 `config/.env.example`에는 생성한 `application.yml`에서 사용하는 변수 이름과 비밀정보가 아닌 기본값이 있습니다. 빈 항목은 테스트 전용 값으로 채워 실행 셸에 주입합니다. `.env.example`을 복사하는 것만으로 애플리케이션에 적용되지는 않습니다.

JWT 키는 테스트용 난수로 생성하고 모듈마다 다르게 사용하세요. 외부 인증도 테스트용 mock 계정만 사용합니다. 실제 운영 접속정보를 이 디렉토리에 저장하지 않습니다.

## 리워드

1. 비어 있는 로컬 PostgreSQL 테스트 DB를 만듭니다.
2. `modules/reward/db/schema.sql`, `modules/send_reward/db/schema.sql` 순서로 DDL을 적용합니다.
3. 각 모듈의 `PT_REWARD_SPRING_DATASOURCE_*`, `PT_SEND_SPRING_DATASOURCE_*` 변수를 테스트 DB로 설정합니다.
4. `reward`의 JWT·클라이언트 계정과 `send_reward`의 인증·포인트 mock 설정을 채웁니다.
5. 모듈 폴더에서 `gradle test`와 `gradle bootJar`를 실행합니다.

`RewardSendIntegrationTest`는 `TEST_DB_URL`이 로컬 주소일 때만 활성화됩니다. 이 테스트는 대상 테이블을 비우므로, 다른 데이터가 없는 전용 테스트 DB에서만 사용합니다. 원본 통합 테스트 실행 스크립트는 이 공개본에 포함하지 않았습니다.

외부 mock 서버 구현은 포함하지 않습니다. 기본값 `127.0.0.1:18090`은 로컬 예제 목적지이며, 서버가 자동 생성되는 것은 아닙니다. `reward`는 기본적으로 로컬 `send_reward`에 건별 요청을 전달합니다.

## 탄소중립 API

`PT_API_SPRING_DATASOURCE_*`와 필수 인증 변수를 별도 테스트 환경으로 설정합니다. `src/main/resources/db`는 추가 DDL이며 전체 DB 생성 스크립트가 아닙니다. BEMS·태양광·자원순환 등의 원천 스키마를 별도로 준비해야 합니다.

기본 `app.preview.read-only: true`는 기존 코드의 시작 수집과 예약 실행을 막습니다. 이 옵션을 켜도 전체 기능이 mock으로 대체되지는 않으며, 조회에는 테스트 DB가 필요합니다.

완전한 프론트엔드 소스와 정적 자산은 제공하지 않으므로 `/carbon` 대시보드는 이 패키지만으로 실행되지 않습니다.
