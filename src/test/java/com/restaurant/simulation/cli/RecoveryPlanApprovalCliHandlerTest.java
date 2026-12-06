package com.restaurant.simulation.cli;

import com.restaurant.common.KitchenService;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.Order;
import com.restaurant.common.OrderStatus;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.simulation.engine.RecoveryPlanApprovalService;
import com.restaurant.simulation.engine.RecoverySimulationEngine;
import com.restaurant.simulation.scenario.DemoKitchenSnapshots;
import com.restaurant.simulation.scenario.ScenarioCatalog;
import com.restaurant.simulation.strategy.LoadBalancingRecoveryStrategy;
import com.restaurant.simulation.strategy.TableSyncRecoveryStrategy;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RecoveryPlanApprovalCliHandlerTest {
    @Test
    void displaysComparedPlansAndAppliesOnlyTheExplicitlyConfirmedChoice() {
        var snapshot = DemoKitchenSnapshots.presentationExample();
        var comparison = comparisonFor(snapshot);
        var kitchen = new RecordingKitchenService(snapshot);

        String output = run("1\ne\n", new RecoveryPlanApprovalService(kitchen), comparison);

        assertTrue(output.contains("APPROVE RECOVERY PLAN"));
        assertTrue(output.contains("Load balancing"));
        assertTrue(output.contains("Table synchronization"));
        assertTrue(output.contains("Plan id:"));
        assertTrue(output.contains("Apply to the live kitchen? (Y/N)"));
        assertTrue(output.contains("Plan approved and applied to the kitchen service:"));
        assertNotNull(kitchen.appliedPlan);
        assertTrue(kitchen.appliedPlan.approved());
        assertFalse(comparison.strategies().get(kitchen.appliedPlan.strategyName()).plan().approved());
        assertEquals(1, kitchen.snapshotReads.get());
        assertEquals(1, kitchen.applyCalls.get());
    }

    @Test
    void cancelAndEndOfInputNeverReadOrWriteTheKitchen() {
        var snapshot = DemoKitchenSnapshots.presentationExample();
        var comparison = comparisonFor(snapshot);

        var cancelledKitchen = new RecordingKitchenService(snapshot);
        String cancelled = run("0\n", new RecoveryPlanApprovalService(cancelledKitchen), comparison);
        assertTrue(cancelled.contains("No plan applied; the live kitchen was not changed."));
        assertEquals(0, cancelledKitchen.snapshotReads.get());
        assertEquals(0, cancelledKitchen.applyCalls.get());

        var eofKitchen = new RecordingKitchenService(snapshot);
        String eof = run("", new RecoveryPlanApprovalService(eofKitchen), comparison);
        assertTrue(eof.contains("Input ended; the live kitchen was not changed."));
        assertEquals(0, eofKitchen.snapshotReads.get());
        assertEquals(0, eofKitchen.applyCalls.get());
    }

    @Test
    void decliningOrInvalidConfirmationDoesNotApplyThePlan() {
        var snapshot = DemoKitchenSnapshots.presentationExample();
        var comparison = comparisonFor(snapshot);

        var declinedKitchen = new RecordingKitchenService(snapshot);
        String declined = run("1\nhayır\n", new RecoveryPlanApprovalService(declinedKitchen), comparison);
        assertTrue(declined.contains("Approval not given; the live kitchen was not changed."));
        assertEquals(0, declinedKitchen.snapshotReads.get());
        assertEquals(0, declinedKitchen.applyCalls.get());

        var invalidThenDeclinedKitchen = new RecordingKitchenService(snapshot);
        String invalidThenDeclined = run("1\nbelki\nn\n",
                new RecoveryPlanApprovalService(invalidThenDeclinedKitchen), comparison);
        assertTrue(invalidThenDeclined.contains("Please enter Y (yes) or N (no)."));
        assertEquals(0, invalidThenDeclinedKitchen.snapshotReads.get());
        assertEquals(0, invalidThenDeclinedKitchen.applyCalls.get());
    }

    @Test
    void invalidSelectionCanBeCorrectedAndStaleRevisionIsReportedWithoutWrite() {
        var snapshot = DemoKitchenSnapshots.presentationExample();
        var comparison = comparisonFor(snapshot);
        var newerSnapshot = new KitchenSnapshot(snapshot.capturedAt(), snapshot.stations(),
                snapshot.revision() + 1, snapshot.simulatedMinute());
        var kitchen = new RecordingKitchenService(newerSnapshot);

        String output = run("not-a-number\n99\n1\nyes\n",
                new RecoveryPlanApprovalService(kitchen), comparison);

        assertTrue(output.contains("Enter a number from the list."));
        assertTrue(output.contains("Plan could not be applied: STALE_PLAN:"));
        assertEquals(1, kitchen.snapshotReads.get());
        assertEquals(0, kitchen.applyCalls.get());
    }

    @Test
    void kitchenRejectionIsPresentedAndDoesNotCrashTheCli() {
        var snapshot = DemoKitchenSnapshots.presentationExample();
        var kitchen = new RecordingKitchenService(snapshot);
        kitchen.applyFailure = new IllegalStateException("INVALID_PLAN");

        String output = run("1\nyes\n", new RecoveryPlanApprovalService(kitchen), comparisonFor(snapshot));

        assertTrue(output.contains("Plan could not be applied: INVALID_PLAN"));
        assertTrue(output.contains("run the rehearsal again with a fresh snapshot."));
        assertEquals(1, kitchen.snapshotReads.get());
        assertEquals(1, kitchen.applyCalls.get());
    }

    private static String run(String input, RecoveryPlanApprovalService service,
                              com.restaurant.simulation.engine.PlanComparisonResult comparison) {
        var bytes = new ByteArrayOutputStream();
        new RecoveryPlanApprovalCliHandler(service).run(new Scanner(input),
                new PrintStream(bytes, true, StandardCharsets.UTF_8), comparison);
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static com.restaurant.simulation.engine.PlanComparisonResult comparisonFor(KitchenSnapshot snapshot) {
        var scenario = ScenarioCatalog.examples().getFirst().scenario();
        return new RecoverySimulationEngine(List.of(
                new TableSyncRecoveryStrategy(), new LoadBalancingRecoveryStrategy()))
                .compare(snapshot, scenario);
    }

    private static final class RecordingKitchenService implements KitchenService {
        private final KitchenSnapshot snapshot;
        private final AtomicInteger snapshotReads = new AtomicInteger();
        private final AtomicInteger applyCalls = new AtomicInteger();
        private RecoveryPlan appliedPlan;
        private RuntimeException applyFailure;

        private RecordingKitchenService(KitchenSnapshot snapshot) {
            this.snapshot = snapshot;
        }

        @Override
        public void submitOrder(Order order) {
            throw new UnsupportedOperationException("Not needed by approval tests.");
        }

        @Override
        public Optional<OrderStatus> getOrderStatus(String orderId) {
            return Optional.empty();
        }

        @Override
        public KitchenSnapshot createSnapshot() {
            snapshotReads.incrementAndGet();
            return snapshot;
        }

        @Override
        public void applyRecoveryPlan(RecoveryPlan plan) {
            applyCalls.incrementAndGet();
            if (applyFailure != null) {
                throw applyFailure;
            }
            appliedPlan = plan;
        }
    }
}
