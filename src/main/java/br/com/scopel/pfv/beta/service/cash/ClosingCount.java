package br.com.scopel.pfv.beta.service.cash;

import java.math.BigDecimal;

public record ClosingCount(BigDecimal cash, BigDecimal pix, BigDecimal credit, BigDecimal debit,
                           BigDecimal extra, String extraNote, CashSplit drawer, CashSplit left) {

    public ClosingCount(BigDecimal cash, BigDecimal pix, BigDecimal credit, BigDecimal debit,
                        BigDecimal extra, String extraNote) {
        this(cash, pix, credit, debit, extra, extraNote, null, null);
    }

    public static ClosingCount split(CashSplit drawer, CashSplit left, BigDecimal pix, BigDecimal credit,
                                     BigDecimal debit, BigDecimal extra, String extraNote) {
        return new ClosingCount(drawer.total(), pix, credit, debit, extra, extraNote, drawer, left);
    }
}
