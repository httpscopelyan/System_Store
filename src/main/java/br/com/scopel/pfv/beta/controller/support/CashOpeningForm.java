package br.com.scopel.pfv.beta.controller.support;

import br.com.scopel.pfv.beta.config.UserSession;
import br.com.scopel.pfv.beta.exception.CashRegisterAlreadyOpenException;
import br.com.scopel.pfv.beta.service.CashRegisterService;
import br.com.scopel.pfv.beta.service.cash.CashSplit;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import java.util.Optional;

public final class CashOpeningForm {

    public static final String MISSING_OPENING_MESSAGE =
            "Informe as cédulas e as moedas da abertura (use 0 se não houver).";
    public static final String OPENED_MESSAGE = "Caixa aberto!";

    private final DrawerSplitInput input;
    private final Label totalLabel;
    private final CashRegisterService cashRegisterService;
    private final UserSession userSession;

    public CashOpeningForm(TextField notesField, TextField coinsField, Label totalLabel,
                           CashRegisterService cashRegisterService, UserSession userSession) {
        this.input = new DrawerSplitInput(notesField, coinsField);
        this.totalLabel = totalLabel;
        this.cashRegisterService = cashRegisterService;
        this.userSession = userSession;
        input.onChanged(this::showTotal);
        showTotal();
    }

    public Result open() {
        CashSplit opening = input.split();
        if (opening == null) {
            return new Result(false, MISSING_OPENING_MESSAGE);
        }
        try {
            Optional<String> warning = cashRegisterService.openingWarning(opening);
            userSession.setCaixaAtual(cashRegisterService.open(userSession.getLoggedUser(), opening));
            input.clear();
            return new Result(true, warning.map(text -> OPENED_MESSAGE + " " + text).orElse(OPENED_MESSAGE));
        } catch (CashRegisterAlreadyOpenException alreadyOpen) {
            return new Result(false, "Já existe um caixa aberto");
        }
    }

    private void showTotal() {
        CashSplit opening = input.split();
        totalLabel.setText("Saldo inicial: " + (opening == null ? "-" : MoneyFormat.format(opening.total())));
    }

    public record Result(boolean opened, String message) {
    }
}
