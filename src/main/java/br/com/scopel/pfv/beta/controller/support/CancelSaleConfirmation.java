package br.com.scopel.pfv.beta.controller.support;

import br.com.scopel.pfv.beta.model.Sale;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;

final class CancelSaleConfirmation {

    static final ButtonType KEEP_SALE = new ButtonType("Não, manter a venda", ButtonBar.ButtonData.CANCEL_CLOSE);
    static final ButtonType CANCEL_SALE = new ButtonType("Sim, cancelar a venda", ButtonBar.ButtonData.OK_DONE);

    private CancelSaleConfirmation() {
    }

    static boolean ask(Sale sale, Window owner) {
        return build(sale, owner).showAndWait().filter(CANCEL_SALE::equals).isPresent();
    }

    static Alert build(Sale sale, Window owner) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, describe(sale), CANCEL_SALE, KEEP_SALE);
        alert.setTitle("Cancelar venda");
        alert.setHeaderText("Cancelar esta venda?");
        if (owner != null) {
            alert.initOwner(owner);
        }
        Button safe = (Button) alert.getDialogPane().lookupButton(KEEP_SALE);
        Button destructive = (Button) alert.getDialogPane().lookupButton(CANCEL_SALE);
        destructive.setDefaultButton(false);
        safe.setDefaultButton(true);
        alert.setOnShown(event -> safe.requestFocus());
        return alert;
    }

    private static String describe(Sale sale) {
        int items = sale.getItems().size();
        if (items == 0) {
            return "A venda está sem itens.";
        }
        return "Itens na venda: " + items + "\nTotal: " + MoneyFormat.format(sale.getTotal());
    }
}
