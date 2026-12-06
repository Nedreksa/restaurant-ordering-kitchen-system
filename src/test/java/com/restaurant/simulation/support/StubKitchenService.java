package com.restaurant.simulation.support;

import com.restaurant.common.KitchenService;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.Order;
import com.restaurant.common.OrderStatus;
import com.restaurant.common.RecoveryPlan;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Test-only KitchenService boundary for the simulation module.
 *
 * <p>This stub serves one immutable fixture and records approved plan submissions;
 * it deliberately does not emulate kitchen queue mutation or order processing.
 * Production composition must use the kitchen module's real implementation.</p>
 */
public final class StubKitchenService implements KitchenService {
    private final KitchenSnapshot snapshot;
    private final AtomicInteger snapshotReadCount = new AtomicInteger();
    private final CopyOnWriteArrayList<RecoveryPlan> appliedPlans = new CopyOnWriteArrayList<>();

    /** Creates a stub around the supplied immutable kitchen fixture. */
    public StubKitchenService(KitchenSnapshot snapshot) {
        this.snapshot = Objects.requireNonNull(snapshot, "snapshot null olamaz.");
    }

    /** Order submission is outside the simulation stub's responsibility. */
    @Override
    public void submitOrder(Order order) {
        throw new UnsupportedOperationException("Bu test stub'ı sipariş işlemeyi desteklemez.");
    }

    /** The fixture contains no live order lifecycle state. */
    @Override
    public Optional<OrderStatus> getOrderStatus(String orderId) {
        Objects.requireNonNull(orderId, "orderId null olamaz.");
        return Optional.empty();
    }

    /** Returns the same immutable fixture and records each boundary read. */
    @Override
    public KitchenSnapshot createSnapshot() {
        snapshotReadCount.incrementAndGet();
        return snapshot;
    }

    /** Records only approved plans based on the fixture's revision. */
    @Override
    public void applyRecoveryPlan(RecoveryPlan plan) {
        Objects.requireNonNull(plan, "plan null olamaz.");
        if (!plan.approved()) {
            throw new IllegalArgumentException("Stub yalnızca onaylanmış planları kabul eder.");
        }
        if (plan.sourceRevision() != snapshot.revision()) {
            throw new IllegalStateException("STALE_PLAN: Plan kaynak revision'ı stub snapshot ile eşleşmiyor.");
        }
        appliedPlans.add(plan);
    }

    /** Number of snapshot reads made through the KitchenService boundary. */
    public int snapshotReadCount() {
        return snapshotReadCount.get();
    }

    /** Immutable history of approved plans submitted during the test. */
    public List<RecoveryPlan> appliedPlans() {
        return List.copyOf(appliedPlans);
    }
}
