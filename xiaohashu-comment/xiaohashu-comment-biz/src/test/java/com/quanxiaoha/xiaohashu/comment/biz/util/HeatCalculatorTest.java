package com.quanxiaoha.xiaohashu.comment.biz.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HeatCalculatorTest {

    @Test
    void shouldUseTutorialWeights() {
        assertEquals(new BigDecimal("108.00"), HeatCalculator.calculateHeat(150, 10));
    }

    @Test
    void zeroCountsShouldProduceZeroHeat() {
        assertEquals(new BigDecimal("0.00"), HeatCalculator.calculateHeat(0, 0));
    }
}
