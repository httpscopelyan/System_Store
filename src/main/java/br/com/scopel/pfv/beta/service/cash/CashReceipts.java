package br.com.scopel.pfv.beta.service.cash;

import br.com.scopel.pfv.beta.model.CashMovement;
import br.com.scopel.pfv.beta.model.CashRegister;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static br.com.scopel.pfv.beta.service.cash.ReceiptText.WIDTH;
import static br.com.scopel.pfv.beta.service.cash.ReceiptText.center;
import static br.com.scopel.pfv.beta.service.cash.ReceiptText.clip;
import static br.com.scopel.pfv.beta.service.cash.ReceiptText.leftRight;
import static br.com.scopel.pfv.beta.service.cash.ReceiptText.line;
import static br.com.scopel.pfv.beta.service.cash.ReceiptText.money;

public final class CashReceipts {

    private static final String EXTRA_NOTE_LABEL = "Obs. extra: ";
    private static final String FORM_INDENT = "      ";
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private CashReceipts() {
    }

    public static String closing(String store, CashRegister cr, List<CashMovement> movements) {
        StringBuilder sb = new StringBuilder();
        appendHeader(sb, store, "FECHAMENTO DE CAIXA", cr);
        if (cr.getClosedAt() != null) {
            sb.append("Fechamento: ").append(DT.format(cr.getClosedAt())).append('\n');
        }
        if (cr.getClosedBy() != null) {
            sb.append("Fechado por: ").append(clip(cr.getClosedBy().getName(), WIDTH - 13)).append('\n');
        }
        sb.append(line()).append('\n');
        sb.append(leftRight("Saldo inicial", money(cr.getOpeningAmount()))).append('\n');
        appendSplit(sb, cr.openingSplit());
        sb.append(leftRight("Saldo esperado", money(cr.getExpectedAmount()))).append('\n');
        sb.append(leftRight("Valor contado", money(cr.getClosingAmount()))).append('\n');
        appendSplit(sb, cr.closingSplit());
        sb.append(leftRight("Diferenca", money(cr.getDifference()))).append('\n');
        CashSplit left = cr.leftInDrawer();
        if (left != null) {
            sb.append(leftRight("Ficou na gaveta", money(left.total()))).append('\n');
            appendSplit(sb, left);
        }
        sb.append(line()).append('\n');
        appendClosingComparison(sb, cr);
        appendMovements(sb, movements);
        sb.append(center("*** NAO E DOCUMENTO FISCAL ***"));
        return sb.toString();
    }

    public static String movements(String store, CashRegister cr, CashOverview overview) {
        StringBuilder sb = new StringBuilder();
        appendHeader(sb, store, "MOVIMENTACAO DO CAIXA", cr);
        sb.append("Impresso:   ").append(DT.format(LocalDateTime.now())).append('\n');
        sb.append(line()).append('\n');
        for (CashMovementRow row : overview.rows()) {
            String when = row.at() == null ? "" : TIME.format(row.at()) + " ";
            String what = row.saleId() != null ? "Venda #" + row.saleId() : row.history();
            sb.append(leftRight(when + clip(what, 22), (row.entry() ? "+" : "-") + money(row.total()))).append('\n');
            appendPaymentForms(sb, row);
        }
        sb.append(line()).append('\n');
        CashSummary summary = overview.summary();
        sb.append(leftRight("Saldo inicial", money(summary.opening()))).append('\n');
        appendSplit(sb, cr.openingSplit());
        sb.append(leftRight("Entrada dinheiro", money(summary.cashIn()))).append('\n');
        sb.append(leftRight("Entrada PIX", money(summary.pix()))).append('\n');
        sb.append(leftRight("Entrada credito", money(summary.credit()))).append('\n');
        sb.append(leftRight("Entrada debito", money(summary.debit()))).append('\n');
        sb.append(leftRight("Entrada extra", money(summary.extra()))).append('\n');
        sb.append(leftRight("Saidas dinheiro", money(summary.cashOut()))).append('\n');
        sb.append(leftRight("Saldo em dinheiro", money(summary.finalBalance()))).append('\n');
        sb.append(line()).append('\n');
        sb.append(center("*** NAO E DOCUMENTO FISCAL ***"));
        return sb.toString();
    }

    private static void appendHeader(StringBuilder sb, String store, String title, CashRegister cr) {
        sb.append(center(store)).append('\n');
        sb.append(center(title)).append('\n');
        sb.append("Caixa #").append(cr.getId() == null ? "-" : cr.getId()).append('\n');
        if (cr.getOperator() != null) {
            sb.append("Abertura por: ").append(clip(cr.getOperator().getName(), WIDTH - 14)).append('\n');
        }
        if (cr.getOpenedAt() != null) {
            sb.append("Abertura:   ").append(DT.format(cr.getOpenedAt())).append('\n');
        }
    }

    private static void appendSplit(StringBuilder sb, CashSplit split) {
        if (split == null) {
            return;
        }
        sb.append(leftRight("  Cedulas", money(split.notes()))).append('\n');
        sb.append(leftRight("  Moedas", money(split.coins()))).append('\n');
    }

    private static void appendPaymentForms(StringBuilder sb, CashMovementRow row) {
        if (row.chargeForm() != null) {
            sb.append(FORM_INDENT).append("Forma: ").append(ascii(row.chargeForm())).append('\n');
            return;
        }
        Map<String, BigDecimal> forms = new LinkedHashMap<>();
        putIfPresent(forms, "Dinheiro", row.cash());
        putIfPresent(forms, "PIX", row.pix());
        putIfPresent(forms, "Credito", row.credit());
        putIfPresent(forms, "Debito", row.debit());
        if (forms.size() > 1) {
            forms.forEach((form, amount) ->
                    sb.append(FORM_INDENT).append(form).append(' ').append(money(amount)).append('\n'));
            return;
        }
        String single = forms.isEmpty() ? (row.saleId() != null ? "A Prazo" : "Dinheiro")
                : forms.keySet().iterator().next();
        sb.append(FORM_INDENT).append("Forma: ").append(single).append('\n');
    }

    private static void putIfPresent(Map<String, BigDecimal> forms, String form, BigDecimal amount) {
        if (amount != null && amount.signum() != 0) {
            forms.put(form, amount);
        }
    }

    private static String ascii(String form) {
        return form.replace('é', 'e');
    }

    private static void appendClosingComparison(StringBuilder sb, CashRegister cr) {
        if (cr.getExpectedPix() == null) {
            return;
        }
        sb.append(center("CONFERENCIA POR FORMA")).append('\n');
        sb.append(columns("", "Esperado", "Contado", "Difer.")).append('\n');
        Map<String, BigDecimal> differences = new LinkedHashMap<>();
        differences.put("Dinheiro", appendComparisonRow(sb, "Dinheiro", cr.getExpectedAmount(), cr.getClosingAmount()));
        differences.put("PIX", appendComparisonRow(sb, "PIX", cr.getExpectedPix(), cr.getCountedPix()));
        differences.put("Credito", appendComparisonRow(sb, "Credito", cr.getExpectedCredit(), cr.getCountedCredit()));
        differences.put("Debito", appendComparisonRow(sb, "Debito", cr.getExpectedDebit(), cr.getCountedDebit()));
        if (cr.getExpectedExtra() != null) {
            differences.put("Extra", appendComparisonRow(sb, "Extra", cr.getExpectedExtra(), cr.getCountedExtra()));
        }
        BigDecimal total = differences.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        appendExtraNote(sb, cr);
        sb.append(line()).append('\n');
        boolean balanced = differences.values().stream().allMatch(difference -> difference.signum() == 0);
        String verdict = balanced ? "CAIXA CONFERE"
                : total.signum() == 0 ? "DIVERGENCIA ENTRE FORMAS"
                : total.signum() < 0 ? "FALTA " + money(total.negate()) : "SOBRA " + money(total);
        sb.append(leftRight("DIFERENCA TOTAL", money(total))).append('\n');
        sb.append(center(verdict)).append('\n');
        appendDivergences(sb, differences);
        sb.append(line()).append('\n');
    }

    private static void appendDivergences(StringBuilder sb, Map<String, BigDecimal> differences) {
        differences.forEach((form, difference) -> {
            if (difference.signum() != 0) {
                sb.append(leftRight("  " + form + (difference.signum() < 0 ? ": falta" : ": sobra"),
                        money(difference.abs()))).append('\n');
            }
        });
    }

    private static void appendExtraNote(StringBuilder sb, CashRegister cr) {
        if (cr.getExtraNote() == null || cr.getExtraNote().isBlank()) {
            return;
        }
        String note = EXTRA_NOTE_LABEL + cr.getExtraNote().trim();
        for (int start = 0; start < note.length(); start += WIDTH) {
            sb.append(note, start, Math.min(note.length(), start + WIDTH)).append('\n');
        }
    }

    private static BigDecimal appendComparisonRow(StringBuilder sb, String label, BigDecimal expected,
                                                  BigDecimal counted) {
        BigDecimal difference = (counted == null ? BigDecimal.ZERO : counted)
                .subtract(expected == null ? BigDecimal.ZERO : expected);
        sb.append(columns(label, number(expected), number(counted), number(difference))).append('\n');
        return difference;
    }

    private static String columns(String label, String expected, String counted, String difference) {
        return String.format("%-9s%10s%10s%10s", clip(label, 9), clip(expected, 10), clip(counted, 10),
                clip(difference, 10));
    }

    private static String number(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP)
                .toPlainString().replace('.', ',');
    }

    private static void appendMovements(StringBuilder sb, List<CashMovement> movements) {
        if (movements == null || movements.isEmpty()) {
            return;
        }
        sb.append(center("MOVIMENTOS DO CAIXA")).append('\n');
        for (CashMovement movement : movements) {
            String when = movement.getCreatedAt() == null ? "" : " " + TIME.format(movement.getCreatedAt());
            sb.append(leftRight(movement.getType().name() + when,
                    money(movement.getAmount().setScale(2, RoundingMode.HALF_UP)))).append('\n');
            if (movement.getReason() != null && !movement.getReason().isBlank()) {
                sb.append("  ").append(clip(movement.getReason(), WIDTH - 2)).append('\n');
            }
        }
        sb.append(line()).append('\n');
    }
}
