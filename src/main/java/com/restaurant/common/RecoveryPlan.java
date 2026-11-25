package com.restaurant.common;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Simülasyon motorunun ürettiği ve yönetici onayı sonrası mutfağa aktarılan değişmez kurtarma planı.
 */
public record RecoveryPlan(
        String planId,
        String strategyName,
        String recommendationReason,
        List<String> affectedOrderIds,
        List<PlannedTaskEntry> plannedTasks,
        Map<String, Integer> waitTimesByOrder,
        Map<Integer, Integer> waitTimesByTable,
        double averageWaitMinutes,
        int maxTableSpreadMinutes,
        boolean approved
) {
    public RecoveryPlan {
        if (planId == null || planId.isBlank()) {
            throw new IllegalArgumentException("planId boş olamaz.");
        }
        if (strategyName == null || strategyName.isBlank()) {
            throw new IllegalArgumentException("strategyName boş olamaz.");
        }
        if (recommendationReason == null || recommendationReason.isBlank()) {
            throw new IllegalArgumentException("recommendationReason boş olamaz.");
        }
        affectedOrderIds = List.copyOf(Objects.requireNonNull(affectedOrderIds, "affectedOrderIds null olamaz."));
        plannedTasks = List.copyOf(Objects.requireNonNull(plannedTasks, "plannedTasks null olamaz."));
        waitTimesByOrder = Map.copyOf(Objects.requireNonNull(waitTimesByOrder, "waitTimesByOrder null olamaz."));
        waitTimesByTable = Map.copyOf(Objects.requireNonNull(waitTimesByTable, "waitTimesByTable null olamaz."));
        if (averageWaitMinutes < 0.0) {
            throw new IllegalArgumentException("averageWaitMinutes negatif olamaz.");
        }
        if (maxTableSpreadMinutes < 0) {
            throw new IllegalArgumentException("maxTableSpreadMinutes negatif olamaz.");
        }
    }

    /**
     * Bu planın yönetici tarafından onaylanmış (approved = true) yeni bir kopyasını döndürür.
     */
    public RecoveryPlan approve() {
        if (this.approved) {
            return this;
        }
        return new RecoveryPlan(
                planId,
                strategyName,
                recommendationReason,
                affectedOrderIds,
                plannedTasks,
                waitTimesByOrder,
                waitTimesByTable,
                averageWaitMinutes,
                maxTableSpreadMinutes,
                true
        );
    }
}
