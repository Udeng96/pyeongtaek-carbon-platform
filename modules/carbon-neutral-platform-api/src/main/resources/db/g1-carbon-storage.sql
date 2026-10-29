








BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '180s';

CREATE OR REPLACE FUNCTION g1.carbon_scale_v1(values_ numeric[], factor_ numeric)
RETURNS numeric[] LANGUAGE sql IMMUTABLE PARALLEL SAFE AS $$
  SELECT array_agg(v * factor_ ORDER BY n) FROM unnest(values_) WITH ORDINALITY AS x(v,n)
$$;

ALTER TABLE g1.bems_stat_hourly
  DROP COLUMN IF EXISTS co2_t, DROP COLUMN IF EXISTS co2_t_hours,
  DROP COLUMN IF EXISTS ch4_kg, DROP COLUMN IF EXISTS ch4_kg_hours,
  DROP COLUMN IF EXISTS n2o_kg, DROP COLUMN IF EXISTS n2o_kg_hours,
  DROP COLUMN IF EXISTS carbon_emission_tco2eq,
  ADD COLUMN IF NOT EXISTS carbon_emission_tco2eq_hours numeric[] GENERATED ALWAYS AS (g1.carbon_scale_v1(ARRAY[val_0, val_1, val_2, val_3, val_4, val_5, val_6, val_7, val_8, val_9, val_10, val_11, val_12, val_13, val_14, val_15, val_16, val_17, val_18, val_19, val_20, val_21, val_22, val_23], 0.0004594106)) STORED;
COMMENT ON COLUMN g1.bems_stat_hourly.carbon_emission_tco2eq_hours IS '시간별 탄소 배출량 tCO2eq: val_N(kWh) x 0.0004594106, 배열 1번=0시';

ALTER TABLE g1.bems_stat_daily
  DROP COLUMN IF EXISTS co2_t, DROP COLUMN IF EXISTS ch4_kg, DROP COLUMN IF EXISTS n2o_kg,
  ADD COLUMN IF NOT EXISTS carbon_emission_tco2eq numeric GENERATED ALWAYS AS (val * 0.0004594106) STORED;
COMMENT ON COLUMN g1.bems_stat_daily.carbon_emission_tco2eq IS '탄소 배출량 tCO2eq: val(kWh) x 0.0004594106';

ALTER TABLE g1.bems_stat_monthly
  DROP COLUMN IF EXISTS co2_t, DROP COLUMN IF EXISTS ch4_kg, DROP COLUMN IF EXISTS n2o_kg,
  ADD COLUMN IF NOT EXISTS carbon_emission_tco2eq numeric GENERATED ALWAYS AS (val * 0.0004594106) STORED;
COMMENT ON COLUMN g1.bems_stat_monthly.carbon_emission_tco2eq IS '탄소 배출량 tCO2eq: val(kWh) x 0.0004594106';

ALTER TABLE g1.krems_stat_hourly
  DROP COLUMN IF EXISTS co2_t, DROP COLUMN IF EXISTS ch4_kg, DROP COLUMN IF EXISTS n2o_kg,
  ADD COLUMN IF NOT EXISTS carbon_reduction_tco2eq numeric GENERATED ALWAYS AS (pow_gen / 1000 * 0.0004594106) STORED;
COMMENT ON COLUMN g1.krems_stat_hourly.carbon_reduction_tco2eq IS '탄소 저감량 tCO2eq: pow_gen(Wh) / 1000 x 0.0004594106 (누적 발전량 아님)';

ALTER TABLE g1.krems_stat_daily
  DROP COLUMN IF EXISTS co2_t, DROP COLUMN IF EXISTS ch4_kg, DROP COLUMN IF EXISTS n2o_kg,
  ADD COLUMN IF NOT EXISTS carbon_reduction_tco2eq numeric GENERATED ALWAYS AS (pow_gen / 1000 * 0.0004594106) STORED;
COMMENT ON COLUMN g1.krems_stat_daily.carbon_reduction_tco2eq IS '탄소 저감량 tCO2eq: pow_gen(Wh) / 1000 x 0.0004594106 (누적 발전량 아님)';

ALTER TABLE g1.krems_stat_monthly
  DROP COLUMN IF EXISTS co2_t, DROP COLUMN IF EXISTS ch4_kg, DROP COLUMN IF EXISTS n2o_kg,
  ADD COLUMN IF NOT EXISTS carbon_reduction_tco2eq numeric GENERATED ALWAYS AS (pow_gen / 1000 * 0.0004594106) STORED;
COMMENT ON COLUMN g1.krems_stat_monthly.carbon_reduction_tco2eq IS '탄소 저감량 tCO2eq: pow_gen(Wh) / 1000 x 0.0004594106 (누적 발전량 아님)';


DROP FUNCTION IF EXISTS g1.carbon_sum_v1(numeric[]);

COMMIT;
