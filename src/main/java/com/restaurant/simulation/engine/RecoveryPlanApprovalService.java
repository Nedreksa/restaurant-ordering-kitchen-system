package com.restaurant.simulation.engine;

import com.restaurant.common.KitchenService;
import com.restaurant.common.KitchenSnapshot;
import com.restaurant.common.RecoveryPlan;

import java.util.Objects;

/** Applies a manager-approved simulation plan through the shared kitchen boundary. */
public final class RecoveryPlanApprovalService {
    private final KitchenService kitchenService;

    public RecoveryPlanApprovalService(KitchenService kitchenService) {
        this.kitchenService = Objects.requireNonNull(kitchenService, "KitchenService null olamaz.");
    }

    /**
     * Converts a proposal into an approved immutable copy and asks KitchenService
     * to apply it, after a helpful stale-revision preflight check.
     *
     * <p>The service implementation remains responsible for repeating every
     * validation and applying the scenario and queue changes atomically. The
     * preflight snapshot alone cannot protect against a concurrent change.</p>
     *
     * @return the approved copy submitted to KitchenService
     * @throws IllegalArgumentException if the supplied plan is null or already approved
     * @throws IllegalStateException if the live kitchen has moved to another revision
     */
    public RecoveryPlan approveAndApply(RecoveryPlan proposal) {
        Objects.requireNonNull(proposal, "Plan null olamaz.");
        if (proposal.approved()) {
            throw new IllegalArgumentException("Only a rehearsal plan that is not approved yet can be selected.");
        }

        KitchenSnapshot current = Objects.requireNonNull(kitchenService.createSnapshot(),
                "KitchenService returned a null snapshot.");
        if (current.revision() != proposal.sourceRevision()) {
            throw new IllegalStateException("STALE_PLAN: Rehearsal revision " + proposal.sourceRevision()
                    + ", live kitchen revision " + current.revision()
                    + ". Run the rehearsal again with a fresh snapshot.");
        }

        RecoveryPlan approvedCopy = proposal.approve();
        kitchenService.applyRecoveryPlan(approvedCopy);
        return approvedCopy;
    }
}
