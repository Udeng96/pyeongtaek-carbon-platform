# carbon-neutral-platform-api

탄소·에너지·시설·시민참여 집계 및 수집 API

원본에서 선별한 Java 소스와 테스트를 포함합니다. 인증값과 운영 주소는 환경변수 또는 로컬 예제 값으로 교체했습니다.

Java 17과 Gradle 8.10이 필요합니다. 이 배포본에서는 원본 Gradle wrapper JAR를 제외했으므로 설치된 Gradle로 `gradle test` 또는 `gradle bootJar`를 실행하세요. `gradlew` 스크립트는 원본 구조 참고용입니다.

`config/.env.example`의 변수는 실행 셸에서 별도로 주입해야 합니다. Spring Boot가 이 파일을 자동으로 읽지는 않습니다. DB URL은 직접 만든 로컬 테스트 DB만 사용하고, 키와 계정은 테스트 전용 값으로 생성하세요. 실제 서비스나 운영 DB를 재현하는 패키지가 아닙니다.

원본 운영 문서·실데이터·배포 설정과 라이브 연계 테스트는 포함하지 않았습니다. 실행 범위와 변경 사항은 루트 문서를 참고하세요.
