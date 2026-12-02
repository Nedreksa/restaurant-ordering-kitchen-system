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
            throw new IllegalArgumentException("Yalnızca henüz onaylanmamış bir prova planı seçilebilir.");
        }

        KitchenSnapshot current = Objects.requireNonNull(kitchenService.createSnapshot(),
                "KitchenService snapshot null döndü.");
        if (current.revision() != proposal.sourceRevision()) {
            throw new IllegalStateException("STALE_PLAN: Prova revision " + proposal.sourceRevision()
                    + ", canlı mutfak revision " + current.revision()
                    + ". Yeni görüntüyle tekrar prova yapın.");
        }

        RecoveryPlan approvedCopy = proposal.approve();
        kitchenService.applyRecoveryPlan(approvedCopy);
        return approvedCopy;
    }
}
