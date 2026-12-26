package br.com.scopel.pfv.beta.service.cash;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record CashSplit(BigDecimal notes, BigDecimal coins) {

    public CashSplit {
        if (notes == null || coins == null) {
            throw new IllegalArgumentException("Informe o valor em cédulas e em moedas (use 0 se não houver).");
        }
        if (notes.signum() < 0 || coins.signum() < 0) {
            throw new IllegalArgumentException("O valor em cédulas e moedas não pode ser negativo.");
        }
        notes = notes.setScale(2, RoundingMode.HALF_UP);
        coins = coins.setScale(2, RoundingMode.HALF_UP);
    }

    public static CashSplit of(BigDecimal notes, BigDecimal coins) {
        return notes == null || coins == null ? null : new CashSplit(notes, coins);
    }

    public BigDecimal total() {
        return notes.add(coins);
    }

    public String describe() {
        return "cédulas " + money(notes) + " + moedas " + money(coins);
    }

    private static String money(BigDecimal value) {
        return "R$ " + value.toPlainString().replace('.', ',');
    }
}
