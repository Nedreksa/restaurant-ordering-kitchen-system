package com.restaurant.simulation.engine;

import com.restaurant.common.KitchenService;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.Order;
import com.restaurant.common.OrderStatus;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.simulation.scenario.DemoKitchenSnapshots;
import com.restaurant.simulation.scenario.ScenarioCatalog;
import com.restaurant.simulation.strategy.LoadBalancingRecoveryStrategy;
import com.restaurant.simulation.strategy.TableSyncRecoveryStrategy;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RecoveryPlanApprovalServiceTest {
    @Test
    void submitsExactlyOneApprovedCopyAfterRevisionMatches() {
        var snapshot = DemoKitchenSnapshots.presentationExample();
        var proposal = proposalFor(snapshot);
        var kitchen = new RecordingKitchenService(snapshot);

        RecoveryPlan applied = new RecoveryPlanApprovalService(kitchen).approveAndApply(proposal);

        assertNotSame(proposal, applied);
        assertFalse(proposal.approved());
        assertTrue(applied.approved());
        assertEquals(proposal.planId(), applied.planId());
        assertEquals(proposal.plannedTasks(), applied.plannedTasks());
        assertSame(applied, kitchen.appliedPlan);
        assertEquals(1, kitchen.snapshotReads.get());
        assertEquals(1, kitchen.applyCalls.get());
    }

    @Test
    void rejectsStaleRevisionBeforeAnyLiveWrite() {
        var original = DemoKitchenSnapshots.presentationExample();
        var proposal = proposalFor(original);
        var newerSnapshot = new KitchenSnapshot(original.capturedAt(), original.stations(),
                original.revision() + 1, original.simulatedMinute());
        var kitchen = new RecordingKitchenService(newerSnapshot);

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> new RecoveryPlanApprovalService(kitchen).approveAndApply(proposal));

        assertTrue(failure.getMessage().contains("STALE_PLAN"));
        assertEquals(1, kitchen.snapshotReads.get());
        assertEquals(0, kitchen.applyCalls.get());
        assertNull(kitchen.appliedPlan);
    }

    @Test
    void refusesAlreadyApprovedPlanBeforeReadingOrWritingKitchen() {
        var proposal = proposalFor(DemoKitchenSnapshots.presentationExample()).approve();
        var kitchen = new RecordingKitchenService(DemoKitchenSnapshots.presentationExample());

        assertThrows(IllegalArgumentException.class,
                () -> new RecoveryPlanApprovalService(kitchen).approveAndApply(proposal));

        assertEquals(0, kitchen.snapshotReads.get());
        assertEquals(0, kitchen.applyCalls.get());
    }

    @Test
    void propagatesKitchenServiceRejectionWithoutRetryingTheWrite() {
        var snapshot = DemoKitchenSnapshots.presentationExample();
        var kitchen = new RecordingKitchenService(snapshot);
        kitchen.applyFailure = new IllegalStateException("INVALID_PLAN");

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> new RecoveryPlanApprovalService(kitchen)
                        .approveAndApply(proposalFor(snapshot)));

        assertEquals("INVALID_PLAN", failure.getMessage());
        assertEquals(1, kitchen.snapshotReads.get());
        assertEquals(1, kitchen.applyCalls.get());
    }

    private static RecoveryPlan proposalFor(KitchenSnapshot snapshot) {
        var scenario = ScenarioCatalog.examples().getFirst().scenario();
        return new RecoverySimulationEngine(List.of(
                new TableSyncRecoveryStrategy(), new LoadBalancingRecoveryStrategy()))
                .compare(snapshot, scenario).strategies().values().iterator().next().plan();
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
