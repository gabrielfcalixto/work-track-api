package br.com.gfctech.project_manager.billing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Dinheiro é BigDecimal com 2 casas e arredondamento bancário. Nunca double. */
public final class Money {

    private Money() {
    }

    public static BigDecimal round(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_EVEN);
    }
}
