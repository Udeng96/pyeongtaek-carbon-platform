-- 수거 장비별 마지막 상태를 저장하는 공개 검토용 DDL.
-- 실제 스키마와 테이블 식별자만 대체했습니다.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '180s';

CREATE SCHEMA IF NOT EXISTS review_only;

CREATE TABLE IF NOT EXISTS review_only.review_only_robot (
  robot_code   varchar(50)  NOT NULL,
  latitude     double precision,
  longitude    double precision,
  robot_status varchar(20),
  battery      integer,
  charging     boolean,
  docked       boolean,
  reported_at  timestamp,
  synced_at    timestamp    NOT NULL,
  CONSTRAINT review_only_robot_pkey PRIMARY KEY (robot_code)
);

COMMENT ON TABLE  review_only.review_only_robot                IS '펫랭 수거로봇 대장. 로봇당 1행, 받을 때마다 덮어쓴다. 위치 이력은 쌓지 않는다';
COMMENT ON COLUMN review_only.review_only_robot.robot_code     IS '로봇 식별자 (응답의 robotId)';
COMMENT ON COLUMN review_only.review_only_robot.latitude       IS '마지막으로 받은 위도. 위치를 받지 못한 로봇은 null';
COMMENT ON COLUMN review_only.review_only_robot.longitude      IS '마지막으로 받은 경도. 위치를 받지 못한 로봇은 null';
COMMENT ON COLUMN review_only.review_only_robot.robot_status   IS '마지막 운행 상태: MOVING/STOPPED/STANDBY/CHARGING/OFFLINE/UNKNOWN. 규격서에 없는 코드는 UNKNOWN 으로 저장';
COMMENT ON COLUMN review_only.review_only_robot.battery        IS '마지막 배터리 잔량 0~100. 받지 못하면 null';
COMMENT ON COLUMN review_only.review_only_robot.charging       IS '마지막 충전 여부';
COMMENT ON COLUMN review_only.review_only_robot.docked         IS '마지막 도킹 여부';
COMMENT ON COLUMN review_only.review_only_robot.reported_at    IS '페트랑이 준 갱신 시각(응답의 updatedAt, KST). 이 값이 오래되면 위치가 현재가 아니다';
COMMENT ON COLUMN review_only.review_only_robot.synced_at      IS '우리가 받은 시각. 오래되면 페트랑 목록에서 빠진 로봇이다';

COMMIT;
