package com.restaurant.common;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KitchenOperationExceptionTest {

    @Test
    void carriesErrorCodeAndTrimmedMessage() {
        var exception = new KitchenOperationException(KitchenErrorCode.STALE_PLAN, "  Plan eski.  ");

        assertEquals(KitchenErrorCode.STALE_PLAN, exception.getErrorCode());
        assertEquals("Plan eski.", exception.getMessage());
        assertInstanceOf(RuntimeException.class, exception);
    }

    @Test
    void keepsCause() {
        var cause = new IllegalArgumentException("kök neden");
        var exception = new KitchenOperationException(KitchenErrorCode.INVALID_PLAN, "Plan geçersiz.", cause);

        assertSame(cause, exception.getCause());
    }

    @Test
    void rejectsMissingCodeOrMessage() {
        assertThrows(NullPointerException.class, () -> new KitchenOperationException(null, "mesaj"));
        assertThrows(IllegalArgumentException.class,
                () -> new KitchenOperationException(KitchenErrorCode.UNKNOWN_ORDER, " "));
        assertThrows(IllegalArgumentException.class,
                () -> new KitchenOperationException(KitchenErrorCode.UNKNOWN_ORDER, null));
    }

    @Test
    void definesAllGuideErrorCodes() {
        assertEquals(List.of("DUPLICATE_ORDER", "UNKNOWN_ORDER", "UNKNOWN_TASK", "INVALID_TRANSITION",
                        "STATION_UNAVAILABLE", "INVALID_PLAN", "STALE_PLAN", "PLAN_NOT_APPROVED",
                        "PLAN_ALREADY_APPLIED"),
                Arrays.stream(KitchenErrorCode.values()).map(Enum::name).toList());
    }
}
