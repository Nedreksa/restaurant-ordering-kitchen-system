package com.restaurant.kitchen.command;

import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.StationType;
import com.restaurant.kitchen.TestOrders;
import com.restaurant.kitchen.service.KitchenFacade;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static com.restaurant.common.OrderStatus.*;
import static com.restaurant.kitchen.TestOrders.line;
import static org.junit.jupiter.api.Assertions.*;

class KitchenCommandTest {

    private KitchenFacade kitchen;
    private KitchenOperations operations;

    @BeforeEach
    void setUp() {
        kitchen = new KitchenFacade();
        kitchen.submitOrder(TestOrders.order("ORD-1", 1,
                line("F1", StationType.FRYER, 8), line("G1", StationType.GRILL, 3)));
        operations = new CommandKitchenOperations(kitchen);
    }

    @Test
    void fullOrderFlowRunsThroughCommands() {
        operations.startTask("F1");
        operations.startTask("G1");
        operations.advanceMinutes(8);
        operations.completeTask("G1");
        operations.completeTask("F1");
        String message = operations.deliverOrder("ORD-1");

        assertEquals(Optional.of(DELIVERED), kitchen.getOrderStatus("ORD-1"));
        assertEquals("Sipariş ORD-1 teslim edildi.", message);
        assertEquals(List.of("Görevi başlat: F1", "Görevi başlat: G1", "Zamanı ilerlet: 8 dk",
                        "Görevi hazır işaretle: G1", "Görevi hazır işaretle: F1", "Siparişi teslim et: ORD-1"),
                operations.commandHistory().stream().map(CommandRecord::description).toList());
        assertTrue(operations.commandHistory().stream().allMatch(CommandRecord::success));
        assertEquals(List.of(1, 2, 3, 4, 5, 6),
                operations.commandHistory().stream().map(CommandRecord::sequence).toList());
    }

    @Test
    void failedCommandIsRecordedRethrownAndLeavesKitchenUnchanged() {
        long revision = kitchen.revision();

        var exception = assertThrows(KitchenOperationException.class, () -> operations.deliverOrder("ORD-1"));

        assertEquals(KitchenErrorCode.INVALID_TRANSITION, exception.getErrorCode());
        assertEquals(Optional.of(PLACED), kitchen.getOrderStatus("ORD-1"));
        assertEquals(revision, kitchen.revision());
        CommandRecord record = operations.commandHistory().getFirst();
        assertFalse(record.success());
        assertEquals(KitchenErrorCode.INVALID_TRANSITION, record.errorCode());
        assertEquals(exception.getMessage(), record.message());
    }

    @Test
    void invalidInputIsRecordedWithoutErrorCode() {
        assertThrows(IllegalArgumentException.class, () -> operations.advanceMinutes(0));

        CommandRecord record = operations.commandHistory().getFirst();
        assertFalse(record.success());
        assertNull(record.errorCode());
        assertEquals(0, kitchen.simulatedMinute());
    }

    @Test
    void historyKeepsSuccessAndFailureInOrder() {
        operations.cancelOrder("ORD-1");
        assertThrows(KitchenOperationException.class, () -> operations.startTask("F1"));

        List<CommandRecord> history = operations.commandHistory();
        assertEquals(List.of(true, false), history.stream().map(CommandRecord::success).toList());
        assertEquals(KitchenErrorCode.UNKNOWN_TASK, history.get(1).errorCode(),
                "İptal edilen siparişin görevleri kuyruktan çıkar.");
        assertEquals(Optional.of(CANCELLED), kitchen.getOrderStatus("ORD-1"));
    }

    @Test
    void commandsDelegateToReceiver() {
        CommandInvoker invoker = new CommandInvoker();

        String message = invoker.execute(new StartPreparationCommand(kitchen, "F1"));

        assertEquals("Görev F1 hazırlanmaya başladı.", message);
        assertEquals(Optional.of(PREPARING), kitchen.getOrderStatus("ORD-1"));
        assertEquals(1, invoker.history().size());
    }

    @Test
    void historyCannotBeModifiedFromOutside() {
        operations.advanceMinutes(1);

        assertThrows(UnsupportedOperationException.class, () -> operations.commandHistory().clear());
        assertEquals(1, operations.commandHistory().size());
    }
}
