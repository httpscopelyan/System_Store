package br.com.scopel.pfv.beta.controller.support;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CancelSaleGateTests {

    private static final long REPEAT_GAP = 33_000_000L;

    private final AtomicLong now = new AtomicLong(1_000L);
    private final CancelSaleGate gate = new CancelSaleGate(now::get);
    private final AtomicInteger questions = new AtomicInteger();

    private boolean press(boolean answer) {
        return gate.approve(() -> {
            questions.incrementAndGet();
            return answer;
        });
    }

    @Test
    void firstRequestAsksAndReturnsTheAnswer() {
        assertTrue(press(true));
        assertEquals(1, questions.get());
    }

    @Test
    void heldKeyAsksOnlyOnce() {
        press(false);
        for (int repeat = 0; repeat < 300; repeat++) {
            now.addAndGet(REPEAT_GAP);
            assertFalse(press(true));
        }
        assertEquals(1, questions.get());
    }

    @Test
    void asksAgainAfterTheKeyStaysQuiet() {
        press(false);
        now.addAndGet(CancelSaleGate.QUIET_NANOS);
        assertTrue(press(true));
        assertEquals(2, questions.get());
    }

    @Test
    void timeSpentAnsweringDoesNotReleaseTheNextRepeat() {
        gate.approve(() -> {
            now.addAndGet(CancelSaleGate.QUIET_NANOS * 3);
            return false;
        });
        now.addAndGet(REPEAT_GAP);
        assertFalse(press(true));
    }

    @Test
    void ignoresRequestsWhileAQuestionIsOpen() {
        gate.approve(() -> {
            now.addAndGet(CancelSaleGate.QUIET_NANOS * 3);
            assertFalse(press(true));
            return false;
        });
        assertEquals(0, questions.get());
    }
}
