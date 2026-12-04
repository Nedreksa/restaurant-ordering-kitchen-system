package com.restaurant.kitchen.command;

import com.restaurant.common.RecoveryPlan;
import com.restaurant.kitchen.service.KitchenFacade;

import java.util.Objects;

/** Yönetici onaylı kurtarma planını canlı mutfağa uygular. */
public final class ApplyRecoveryPlanCommand implements KitchenCommand {

    private final KitchenFacade kitchen;
    private final RecoveryPlan plan;

    public ApplyRecoveryPlanCommand(KitchenFacade kitchen, RecoveryPlan plan) {
        this.kitchen = Objects.requireNonNull(kitchen, "kitchen null olamaz.");
        this.plan = Objects.requireNonNull(plan, "plan null olamaz.");
    }

    @Override
    public String execute() {
        kitchen.applyRecoveryPlan(plan);
        return "Plan " + plan.planId() + " (" + plan.strategyName() + ") uygulandı; senaryo: "
                + plan.scenario().name() + ".";
    }

    @Override
    public String description() {
        return "Kurtarma planını uygula: " + plan.planId();
    }
}
