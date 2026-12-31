package com.ethnicretail.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class MoneyUtil {
    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    public static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private MoneyUtil() {
    }

    public static BigDecimal scale(BigDecimal value) {
        if (value == null) {
            return ZERO;
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal pctOf(BigDecimal base, BigDecimal pct) {
        if (base == null || pct == null || pct.compareTo(BigDecimal.ZERO) <= 0) {
            return ZERO;
        }
        return base.multiply(pct).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal nonNegative(BigDecimal value) {
        BigDecimal scaled = scale(value);
        return scaled.compareTo(BigDecimal.ZERO) < 0 ? ZERO : scaled;
    }
}
