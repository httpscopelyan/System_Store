package br.com.scopel.pfv.beta.service;

import br.com.scopel.pfv.beta.hardware.PrinterPort;
import br.com.scopel.pfv.beta.model.CardType;
import br.com.scopel.pfv.beta.model.CashMovement;
import br.com.scopel.pfv.beta.model.CashRegister;
import br.com.scopel.pfv.beta.model.DirectCharge;
import br.com.scopel.pfv.beta.model.PaymentMethod;
import br.com.scopel.pfv.beta.model.Sale;
import br.com.scopel.pfv.beta.model.SaleItem;
import br.com.scopel.pfv.beta.service.cash.CashOverview;
import br.com.scopel.pfv.beta.service.cash.CashReceipts;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static br.com.scopel.pfv.beta.service.cash.ReceiptText.WIDTH;
import static br.com.scopel.pfv.beta.service.cash.ReceiptText.center;
import static br.com.scopel.pfv.beta.service.cash.ReceiptText.clip;
import static br.com.scopel.pfv.beta.service.cash.ReceiptText.leftRight;
import static br.com.scopel.pfv.beta.service.cash.ReceiptText.line;
import static br.com.scopel.pfv.beta.service.cash.ReceiptText.money;

@Service
public class ReceiptService {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final AppSettingService appSettingService;
    private final PrinterPort printer;

    public ReceiptService(AppSettingService appSettingService, PrinterPort printer) {
        this.appSettingService = appSettingService;
        this.printer = printer;
    }

    public String buildSaleReceipt(Sale sale) {
        return buildSaleReceipt(sale, List.of(), false);
    }

    public String buildSaleReceipt(Sale sale, ReceiptPayment payment) {
        return buildSaleReceipt(sale, singlePayment(payment), false);
    }

    public String buildSaleReceiptCopy(Sale sale, ReceiptPayment payment) {
        return buildSaleReceipt(sale, singlePayment(payment), true);
    }

    public void printSaleReceiptCopy(Sale sale, ReceiptPayment payment) {
        printer.print(buildSaleReceiptCopy(sale, payment));
    }

    public String buildSplitSaleReceipt(Sale sale, List<ReceiptPayment> payments) {
        return buildSaleReceipt(sale, payments, false);
    }

    public String buildSplitSaleReceiptCopy(Sale sale, List<ReceiptPayment> payments) {
        return buildSaleReceipt(sale, payments, true);
    }

    public void printSplitSaleReceipt(Sale sale, List<ReceiptPayment> payments) {
        printer.print(buildSplitSaleReceipt(sale, payments));
    }

    public void printSplitSaleReceiptCopy(Sale sale, List<ReceiptPayment> payments) {
        printer.print(buildSplitSaleReceiptCopy(sale, payments));
    }

    public String buildDirectChargeReceiptCopy(DirectCharge charge) {
        String store = appSettingService.getString("store.name", "MERCADO");
        StringBuilder sb = new StringBuilder();
        sb.append(center(store)).append('\n');
        sb.append(center("COBRANCA - CUPOM NAO FISCAL")).append('\n');
        sb.append(center("*** 2a VIA ***")).append('\n');
        if (charge.getCreatedAt() != null) {
            sb.append(DT.format(charge.getCreatedAt())).append('\n');
        }
        sb.append("Cobranca #").append(charge.getId() == null ? "-" : charge.getId()).append('\n');
        if (charge.getOperator() != null) {
            sb.append("Operador: ").append(clip(charge.getOperator().getName(), WIDTH - 10)).append('\n');
        }
        sb.append(line()).append('\n');
        sb.append(leftRight("TOTAL", money(charge.getAmount()))).append('\n');
        sb.append(leftRight("Pagamento", paymentName(new ReceiptPayment(charge.getMethod(), charge.getCardType(),
                null, null)))).append('\n');
        if (charge.getNote() != null && !charge.getNote().isBlank()) {
            String note = "Obs.: " + charge.getNote().trim();
            for (int start = 0; start < note.length(); start += WIDTH) {
                sb.append(note, start, Math.min(note.length(), start + WIDTH)).append('\n');
            }
        }
        sb.append(line()).append('\n');
        sb.append(center("*** NAO E DOCUMENTO FISCAL ***"));
        return sb.toString();
    }

    public void printDirectChargeReceiptCopy(DirectCharge charge) {
        printer.print(buildDirectChargeReceiptCopy(charge));
    }

    private List<ReceiptPayment> singlePayment(ReceiptPayment payment) {
        return payment == null ? List.of() : List.of(payment);
    }

    private String buildSaleReceipt(Sale sale, List<ReceiptPayment> payments, boolean copy) {
        String store = appSettingService.getString("store.name", "MERCADO");
        StringBuilder sb = new StringBuilder();
        sb.append(center(store)).append('\n');
        sb.append(center("CUPOM NAO FISCAL")).append('\n');
        if (copy) {
            sb.append(center("*** 2a VIA ***")).append('\n');
        }
        if (sale.getCreatedAt() != null) {
            sb.append(DT.format(sale.getCreatedAt())).append('\n');
        }
        sb.append("Venda #").append(sale.getId() == null ? "-" : sale.getId()).append('\n');
        if (sale.getOperator() != null) {
            sb.append("Operador: ").append(clip(sale.getOperator().getName(), WIDTH - 10)).append('\n');
        }
        sb.append(line()).append('\n');

        for (SaleItem item : sale.getItems()) {
            String desc = item.getProduct().getDescription();
            sb.append(clip(desc, WIDTH)).append('\n');
            String quantityText = item.getUnit().pricedPerHundredGrams()
                    ? item.getUnit().soldQuantityText(item.getQuantity())
                    : strip(item.getQuantity());
            String calc = quantityText + " x " + money(item.getUnitPrice()) + item.getUnit().priceSuffix();
            sb.append(leftRight(calc, money(item.getTotalPrice()))).append('\n');
        }

        sb.append(line()).append('\n');
        if (sale.getDiscount() != null && sale.getDiscount().signum() > 0) {
            sb.append(leftRight("Desconto", "-" + money(sale.getDiscount()))).append('\n');
        }
        if (sale.getSurcharge() != null && sale.getSurcharge().signum() > 0) {
            sb.append(leftRight("Acrescimo", "+" + money(sale.getSurcharge()))).append('\n');
        }
        sb.append(leftRight("TOTAL", money(sale.getTotal()))).append('\n');
        appendPayments(sb, payments);
        sb.append(line()).append('\n');
        sb.append(center("*** NAO E DOCUMENTO FISCAL ***"));
        return sb.toString();
    }

    public String buildPrinterTest() {
        String store = appSettingService.getString("store.name", "MERCADO");
        StringBuilder sb = new StringBuilder();
        sb.append(center(store)).append('\n');
        sb.append(center("TESTE DE IMPRESSAO")).append('\n');
        sb.append(DT.format(java.time.LocalDateTime.now())).append('\n');
        sb.append(line()).append('\n');
        sb.append("1234567890123456789012345678901234567890").append('\n');
        sb.append("ABCDEFGHIJKLMNOPQRSTUVWXYZ abcdefghijklm").append('\n');
        sb.append(leftRight("Item de exemplo", money(new BigDecimal("12.50")))).append('\n');
        sb.append(leftRight("TOTAL", money(new BigDecimal("12.50")))).append('\n');
        sb.append(line()).append('\n');
        sb.append(center("Se voce le isto, a impressora")).append('\n');
        sb.append(center("esta funcionando.")).append('\n');
        sb.append(center("*** NAO E DOCUMENTO FISCAL ***"));
        return sb.toString();
    }

    public void printPrinterTest() {
        printer.print(buildPrinterTest());
    }

    public void printSaleReceipt(Sale sale) {
        printer.print(buildSaleReceipt(sale));
    }

    public void printSaleReceipt(Sale sale, ReceiptPayment payment) {
        printer.print(buildSaleReceipt(sale, payment));
    }

    private void appendPayments(StringBuilder sb, List<ReceiptPayment> payments) {
        if (payments == null || payments.isEmpty()) {
            return;
        }
        if (payments.size() == 1) {
            appendPayment(sb, payments.get(0));
            return;
        }
        sb.append(center("PAGAMENTO DIVIDIDO")).append('\n');
        BigDecimal totalChange = BigDecimal.ZERO;
        for (ReceiptPayment payment : payments) {
            if (payment == null || payment.method() == null) {
                continue;
            }
            sb.append(leftRight(paymentName(payment), money(payment.received()))).append('\n');
            totalChange = totalChange.add(payment.change() == null ? BigDecimal.ZERO : payment.change());
        }
        if (totalChange.signum() > 0) {
            sb.append(leftRight("Troco", money(totalChange))).append('\n');
        }
    }

    private void appendPayment(StringBuilder sb, ReceiptPayment payment) {
        if (payment == null || payment.method() == null) {
            return;
        }
        sb.append(leftRight("Pagamento", paymentName(payment))).append('\n');
        if (payment.method() == PaymentMethod.DINHEIRO && payment.received() != null) {
            sb.append(leftRight("Recebido", money(payment.received()))).append('\n');
            sb.append(leftRight("Troco", money(payment.change()))).append('\n');
        }
    }

    private String paymentName(ReceiptPayment payment) {
        return switch (payment.method()) {
            case DINHEIRO -> "Dinheiro";
            case PIX -> "PIX";
            case PRAZO -> "A Prazo";
            case CARTAO -> payment.cardType() == CardType.DEBITO ? "Cartao de Debito"
                    : payment.cardType() == CardType.CREDITO ? "Cartao de Credito" : "Cartao";
        };
    }

    public String buildCashCloseReceipt(CashRegister cr) {
        return buildCashCloseReceipt(cr, List.of());
    }

    public String buildCashCloseReceipt(CashRegister cr, List<CashMovement> movements) {
        return CashReceipts.closing(appSettingService.getString("store.name", "MERCADO"), cr, movements);
    }

    public String buildCashMovementsReceipt(CashRegister cr, CashOverview overview) {
        return CashReceipts.movements(appSettingService.getString("store.name", "MERCADO"), cr, overview);
    }

    public void printCashMovementsReceipt(CashRegister cr, CashOverview overview) {
        printer.print(buildCashMovementsReceipt(cr, overview));
    }

    public void printText(String text) {
        printer.print(text);
    }

    public void printCashCloseReceipt(CashRegister cr) {
        printer.print(buildCashCloseReceipt(cr));
    }

    public void printCashCloseReceipt(CashRegister cr, List<CashMovement> movements) {
        printer.print(buildCashCloseReceipt(cr, movements));
    }

    private String strip(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
