# 탄소중립 플랫폼 프론트엔드 — 실제 원본 선별본

2026.12 최신 확인 브랜치의 소스 일부입니다. 독립적으로 재구현한 예제가 아니라 실제 화면 변경에 포함된 파일을 공개용으로 정리했습니다. 팀 공동 개발 프로젝트이므로 전체 화면을 단독 개발했다는 의미는 아닙니다.

| 파일 | 구현 |
| --- | --- |
| [statsBackend.ts](src/api/statsBackend.ts) | 15초 상태 조회 및 응답 타입 |
| [mapStore.ts](src/store/mapStore.ts) | 장비별 선택 상태 및 일괄 표시 |
| [FacilitySelectBox.tsx](src/components/facility/info/FacilitySelectBox.tsx) | 그룹과 장비 선택 연동 |
| [gis-layer.tsx](src/components/gis/gis-layer.tsx) | 수신 상태·마지막 확인 위치 팝업 |
| [MapLegend.tsx](src/components/map/MapLegend.tsx) | 표시 상태 기반 범례 |
| [MapView 실제 발췌](source-excerpts/) | 마커 생성과 이동 분리, 선택 및 팝업 |

실제 운영 지도 레이어 식별자는 대체했고 예시 시각은 가상 값으로 바꿨습니다. 전체 MapView에는 운영용 지도 설정이 포함되므로 **관련 코드 구간만 발췌**했습니다. 이미지·지도 데이터·전체 의존성·설정 파일은 제공하지 않습니다. 독립 실행 패키지가 아니며 타입 검사나 전체 빌드는 하지 않았습니다. 발췌 파일은 독립적으로 컴파일되는 파일이 아닙니다. 화면 코드와 API의 실제 구현 구조를 확인하기 위한 자료입니다.

## 데이터 모니터링 최신 원본

- [MonitoringPage.tsx](src/pages/MonitoringPage.tsx): 조회 기간 검증, 히트맵 셀에 따른 종류·상태 필터, 정렬, 페이지 이동, 지도 선택과 데이터 내보내기.
- [MonitoringMap.tsx](src/components/monitoring/MonitoringMap.tsx): 좌표 검증, 마커 클러스터링, 지도 선택, 지도 이동 및 클린업.
- [MonitoringResourceList.tsx](src/components/monitoring/list/MonitoringResourceList.tsx): 정렬 헤더, 빈 목록 상태, 최소 높이 및 선택 연동.

세 파일은 최신 실제 개발 브랜치 원본입니다. 지도 그룹 표시명만 일반화하고 실제 시설 위치·데이터와 지도 자산은 포함하지 않았습니다. API와 UI의 일부 의존성은 포함되지 않아 독립 실행·전체 빌드·타입 검사는 검증하지 않았습니다.
