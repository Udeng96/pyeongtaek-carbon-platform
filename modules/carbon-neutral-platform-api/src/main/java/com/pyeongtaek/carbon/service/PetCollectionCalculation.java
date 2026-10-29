package com.pyeongtaek.carbon.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** 홈과 통계가 동일한 원본 무게(g)로 표시값을 계산한다. */
public final class PetCollectionCalculation {
    private PetCollectionCalculation() {}

    /**
     * 페트병 1톤 수거 시 소각대체로 인한 온실가스 감축량 (tCO₂eq/t).
     * 소각하지 않고 수거했으므로, 태웠다면 나왔을 온실가스만큼 줄인 것으로 본다.
     * <p>
     * 출처: 배출량산정_tool "4. 페트병 수거시 소각량"
     * (시트 주석 — "페트병 1,000톤 수거시 소각대체로 인한 감축량" = 2,764.155)
     *
     * <pre>
     * ① 태울 때 나오는 CO₂
     *    건조물질함량(dm) 1 × 탄소함유율(CF) 0.75 × 화석탄소함유율(FCF) 1
     *      × 산화계수(OF) 1 × 변환계수 3.664 = 2.748 tCO₂/t
     *    (3.664 는 엑셀에서 지정한 계수이며 44/12의 정확값과 다름, 탄소가 CO₂ 로 바뀌는 배수)
     *
     * ② 함께 나오는 CH₄·N₂O 를 지구온난화지수(GWP)로 CO₂ 환산
     *    CH₄ 0.0002 ㎏/t × 21 / 1000 = 0.0000042 t
     *    N₂O 52.1    g/t × 310 / 1000000 = 0.016151  t
     *
     * ③ 합계 2.748 + 0.0000042 + 0.016151 = 2.7641552 tCO₂eq/t
     * </pre>
     */
    private static final BigDecimal PET_CO2EQ_PER_TON = new BigDecimal("2.7641552");

    public static BigDecimal weightKg(long weightGrams) {
        return BigDecimal.valueOf(weightGrams).movePointLeft(3).setScale(1, RoundingMode.HALF_UP);
    }

    public static BigDecimal co2Reduction(long weightGrams) {
        return BigDecimal.valueOf(weightGrams).movePointLeft(6).multiply(PET_CO2EQ_PER_TON);
    }
}
