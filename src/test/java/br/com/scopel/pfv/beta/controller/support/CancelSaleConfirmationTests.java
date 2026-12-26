package br.com.scopel.pfv.beta.controller.support;

import br.com.scopel.pfv.beta.model.Sale;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIf;

import java.awt.GraphicsEnvironment;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisabledIf("isHeadless")
class CancelSaleConfirmationTests {

    static boolean isHeadless() {
        return GraphicsEnvironment.isHeadless();
    }

    @BeforeAll
    static void startToolkit() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException toolkitAlreadyStarted) {
            return;
        }
        Platform.setImplicitExit(false);
    }

    @Test
    void enterFromAScannerKeepsTheSale() throws Exception {
        assertEquals(CancelSaleConfirmation.KEEP_SALE, answerWith(KeyCode.ENTER));
    }

    @Test
    void escapeKeepsTheSale() throws Exception {
        assertEquals(CancelSaleConfirmation.KEEP_SALE, answerWith(KeyCode.ESCAPE));
    }

    private static ButtonType answerWith(KeyCode key) throws Exception {
        CompletableFuture<ButtonType> answer = new CompletableFuture<>();
        Platform.runLater(() -> {
            Alert alert = CancelSaleConfirmation.build(new Sale(), null);
            alert.resultProperty().addListener((observable, previous, result) -> answer.complete(result));
            alert.show();
            Platform.runLater(() -> {
                Node focused = alert.getDialogPane().getScene().getFocusOwner();
                Event.fireEvent(focused, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key,
                        false, false, false, false));
                Event.fireEvent(focused, new KeyEvent(KeyEvent.KEY_RELEASED, "", "", key,
                        false, false, false, false));
            });
        });
        return answer.get(10, TimeUnit.SECONDS);
    }
}
