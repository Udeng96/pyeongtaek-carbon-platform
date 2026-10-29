





BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '180s';

ALTER TABLE g4.petlang_collection_hourly
  DROP COLUMN IF EXISTS co2_t, DROP COLUMN IF EXISTS ch4_kg, DROP COLUMN IF EXISTS n2o_kg,
  ADD COLUMN IF NOT EXISTS carbon_reduction_tco2eq numeric GENERATED ALWAYS AS (total_weight::numeric / 1000000 * 2.7641552) STORED;
COMMENT ON COLUMN g4.petlang_collection_hourly.carbon_reduction_tco2eq IS 'PET 수거 탄소 저감량 tCO2eq: 그날 누적 무게(g) / 1e6 x 2.7641552';

ALTER TABLE g4.petlang_collection_daily
  DROP COLUMN IF EXISTS co2_t, DROP COLUMN IF EXISTS ch4_kg, DROP COLUMN IF EXISTS n2o_kg,
  ADD COLUMN IF NOT EXISTS carbon_reduction_tco2eq numeric GENERATED ALWAYS AS (total_weight::numeric / 1000000 * 2.7641552) STORED;
COMMENT ON COLUMN g4.petlang_collection_daily.carbon_reduction_tco2eq IS 'PET 수거 탄소 저감량 tCO2eq: 무게(g) / 1e6 x 2.7641552';

ALTER TABLE g4.petlang_collection_monthly
  DROP COLUMN IF EXISTS co2_t, DROP COLUMN IF EXISTS ch4_kg, DROP COLUMN IF EXISTS n2o_kg,
  ADD COLUMN IF NOT EXISTS carbon_reduction_tco2eq numeric GENERATED ALWAYS AS (total_weight::numeric / 1000000 * 2.7641552) STORED;
COMMENT ON COLUMN g4.petlang_collection_monthly.carbon_reduction_tco2eq IS 'PET 수거 탄소 저감량 tCO2eq: 무게(g) / 1e6 x 2.7641552';

COMMIT;
