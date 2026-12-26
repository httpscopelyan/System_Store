package br.com.scopel.pfv.beta.service.cash;

import br.com.scopel.pfv.beta.model.CashRegister;

import java.util.Optional;

public final class OpeningCheck {

    private OpeningCheck() {
    }

    public static Optional<String> warning(CashRegister previous, CashSplit opening) {
        CashSplit left = previous == null ? null : previous.leftInDrawer();
        if (left == null || (left.notes().compareTo(opening.notes()) == 0
                && left.coins().compareTo(opening.coins()) == 0)) {
            return Optional.empty();
        }
        return Optional.of("Atenção: no caixa #" + previous.getId() + " ficaram na gaveta " + left.describe()
                + ", mas a abertura tem " + opening.describe() + ".");
    }
}
