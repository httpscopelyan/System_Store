package br.com.scopel.pfv.beta;

import br.com.scopel.pfv.beta.model.CashRegister;
import br.com.scopel.pfv.beta.model.User;
import br.com.scopel.pfv.beta.repository.UserRepository;
import br.com.scopel.pfv.beta.service.CashRegisterService;
import br.com.scopel.pfv.beta.service.ReceiptService;
import br.com.scopel.pfv.beta.service.cash.CashClosingService;
import br.com.scopel.pfv.beta.service.cash.CashSplit;
import br.com.scopel.pfv.beta.service.cash.CashSummaryService;
import br.com.scopel.pfv.beta.service.cash.ClosingCount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class CashDrawerSplitTests {

    @Autowired private CashRegisterService cashRegisterService;
    @Autowired private CashClosingService closingService;
    @Autowired private CashSummaryService cashSummaryService;
    @Autowired private ReceiptService receiptService;
    @Autowired private UserRepository userRepository;

    private User operator;

    @BeforeEach
    void createOperator() {
        operator = new User();
        operator.setName("Operador Gaveta");
        operator.setLogin("split_" + UUID.randomUUID());
        operator.setPassword("x");
        operator.setRole(User.Role.OPERADOR);
        operator.setActive(true);
        operator = userRepository.save(operator);
    }

    private static CashSplit split(String notes, String coins) {
        return new CashSplit(new BigDecimal(notes), new BigDecimal(coins));
    }

    private static ClosingCount count(CashSplit drawer, CashSplit left) {
        BigDecimal zero = BigDecimal.ZERO;
        return ClosingCount.split(drawer, left, zero, zero, zero, zero, null);
    }

    @Test
    void openingAndClosingAddNotesAndCoinsAndRecordWhoClosed() {
        CashRegister register = cashRegisterService.open(operator, split("100", "50"));
        assertEquals(new BigDecimal("150.00"), register.getOpeningAmount());

        CashRegister closed = closingService.close(register.getId(),
                count(split("120", "20"), split("50", "20")), operator);

        assertEquals(new BigDecimal("140.00"), closed.getClosingAmount());
        assertEquals(0, new BigDecimal("-10").compareTo(closed.getDifference()));
        assertEquals(split("120", "20"), closed.closingSplit());
        assertEquals(split("50", "20"), closed.leftInDrawer());
        assertEquals(operator.getId(), closed.getClosedBy().getId());
        String receipt = receiptService.buildCashCloseReceipt(closed);
        assertTrue(receipt.contains("Fechado por: Operador Gaveta"));
        assertTrue(receipt.contains("Ficou na gaveta"));
        assertTrue(receipt.contains("Moedas"));
    }

    @Test
    void openingDifferentFromWhatWasLeftWarnsWithoutBlocking() {
        CashRegister register = cashRegisterService.open(operator, split("100", "50"));
        closingService.close(register.getId(), count(split("100", "50"), split("40", "30")), operator);

        assertTrue(cashRegisterService.openingWarning(split("40", "10")).orElseThrow().contains("ficaram na gaveta"));
        assertTrue(cashRegisterService.openingWarning(split("40", "30")).isEmpty());
        assertEquals(new BigDecimal("50.00"),
                cashRegisterService.open(operator, split("40", "10")).getOpeningAmount());
    }

    @Test
    void leavingMoreThanWasCountedIsAcceptedWithoutChangingTheDifference() {
        CashRegister register = cashRegisterService.open(operator, split("100", "50"));

        CashRegister closed = closingService.close(register.getId(),
                count(split("100", "50"), split("200", "60")), operator);

        assertEquals(split("200", "60"), closed.leftInDrawer());
        assertEquals(0, BigDecimal.ZERO.compareTo(closed.getDifference()));
    }

    @Test
    void differencesThatCancelEachOtherAreNamedInsteadOfReportedAsBalanced() {
        CashRegister register = cashRegisterService.open(operator, split("100", "50"));
        BigDecimal zero = BigDecimal.ZERO;

        CashRegister closed = closingService.close(register.getId(), ClosingCount.split(
                split("100", "40"), split("0", "0"), BigDecimal.TEN, zero, zero, zero, null), operator);

        String receipt = receiptService.buildCashCloseReceipt(closed);
        assertTrue(receipt.contains("DIVERGENCIA ENTRE FORMAS"));
        assertTrue(receipt.contains("Dinheiro: falta"));
        assertTrue(receipt.contains("PIX: sobra"));
    }

    @Test
    void movementReceiptShowsThePaymentFormOfEveryMovement() {
        CashRegister register = cashRegisterService.open(operator, split("100", "50"));
        cashRegisterService.withdrawal(register.getId(), new BigDecimal("10"), "Teste", operator);

        String receipt = receiptService.buildCashMovementsReceipt(register, cashSummaryService.overview(register));

        assertTrue(receipt.contains("Forma: Dinheiro"));
    }
}
