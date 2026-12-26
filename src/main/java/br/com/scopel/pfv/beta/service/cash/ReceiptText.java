package br.com.scopel.pfv.beta.service.cash;

import java.math.BigDecimal;

public final class ReceiptText {

    public static final int WIDTH = 40;

    private ReceiptText() {
    }

    public static String money(BigDecimal value) {
        return "R$ " + (value == null ? "0,00" : value.toPlainString().replace('.', ','));
    }

    public static String clip(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() > max ? text.substring(0, max) : text;
    }

    public static String center(String text) {
        String clipped = clip(text, WIDTH);
        int pad = (WIDTH - clipped.length()) / 2;
        return " ".repeat(Math.max(0, pad)) + clipped;
    }

    public static String leftRight(String left, String right) {
        String clippedLeft = clip(left, WIDTH);
        String clippedRight = clip(right, WIDTH);
        int space = WIDTH - clippedLeft.length() - clippedRight.length();
        return clippedLeft + " ".repeat(Math.max(1, space)) + clippedRight;
    }

    public static String line() {
        return "-".repeat(WIDTH);
    }
}
