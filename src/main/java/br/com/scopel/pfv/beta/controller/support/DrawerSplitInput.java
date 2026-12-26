package br.com.scopel.pfv.beta.controller.support;

import br.com.scopel.pfv.beta.service.cash.CashSplit;
import javafx.scene.control.TextField;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class DrawerSplitInput {

    private final TextField notesField;
    private final TextField coinsField;

    public DrawerSplitInput(TextField notesField, TextField coinsField) {
        this.notesField = notesField;
        this.coinsField = coinsField;
    }

    public void onChanged(Runnable listener) {
        notesField.textProperty().addListener((observable, previous, current) -> listener.run());
        coinsField.textProperty().addListener((observable, previous, current) -> listener.run());
    }

    public CashSplit split() {
        BigDecimal notes = DecimalInput.parseOrNull(notesField.getText());
        BigDecimal coins = DecimalInput.parseOrNull(coinsField.getText());
        if (notes == null || coins == null || notes.signum() < 0 || coins.signum() < 0) {
            return null;
        }
        return new CashSplit(notes, coins);
    }

    public void show(CashSplit split) {
        notesField.setText(split == null ? "" : plain(split.notes()));
        coinsField.setText(split == null ? "" : plain(split.coins()));
    }

    public void clear() {
        show(null);
    }

    public void setEditable(boolean editable) {
        notesField.setEditable(editable);
        coinsField.setEditable(editable);
    }

    public static String plain(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }
}
