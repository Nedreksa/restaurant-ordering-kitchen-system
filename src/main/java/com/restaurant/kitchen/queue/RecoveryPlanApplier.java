package com.restaurant.kitchen.queue;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.PlannedTaskEntry;
import com.restaurant.common.RecoveryPlan;
import com.restaurant.common.StationType;
import com.restaurant.kitchen.station.KitchenStation;
import com.restaurant.kitchen.station.KitchenTask;
import com.restaurant.kitchen.station.StationRouter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Onaylı kurtarma planının içeriğini canlı mutfağa göre doğrular ve tamamı geçerliyse
 * tüm istasyonlara birlikte uygular (PROJECT_GUIDE bölüm 6).
 *
 * <p>Onay, tekrar kullanım ve revision kontrolleri çağıran servisin sorumluluğundadır.
 * Bu sınıf şunları denetler: hedef istasyon mutfakta var; plandaki her görev canlı mutfakta
 * hâlâ bekliyor (QUEUED/DELAYED); görevin istasyonu, siparişi ve masası değişmemiş; her
 * istasyonun bekleyen görevlerinin tamamı planda tam bir kez yer alıyor. Aktif veya hazır
 * görevler sıraya konamaz.</p>
 *
 * <p>Senaryo, hedef istasyonda bitmemiş işlerin kalan süresini {@code ceil(kalan × çarpan)}
 * ile günceller ve kesintiyi {@code max(mevcut, yeni)} olarak başlatır; hazırlığı bitmiş
 * (kalan 0) aktif işler değişmez. Önce tüm değişiklikler hazırlanır; doğrulamada hata
 * olursa hiçbir istasyon değişmez.</p>
 */
public final class RecoveryPlanApplier {

    /**
     * @return uygulanan değişikliklerin özeti
     * @throws KitchenOperationException INVALID_PLAN plan canlı mutfakla tutarsızsa; mutfak değişmez
     */
    public RecoveryReport apply(RecoveryPlan plan, StationRouter router) {
        Objects.requireNonNull(plan, "plan null olamaz.");
        Objects.requireNonNull(router, "router null olamaz.");
        DisruptionScenario scenario = plan.scenario();
        KitchenStation target = router.station(scenario.targetStation()).orElseThrow(() ->
                invalid("The scenario target station is not in the kitchen: " + scenario.targetStation()));

        Map<StationType, List<String>> before = currentQueues(router);
        Map<StationType, List<String>> after = plannedQueues(plan, router);
        Map<String, Integer> newRemaining = scaledRemaining(target, scenario.loadMultiplier());

        Map<String, List<Integer>> changes = new LinkedHashMap<>();
        newRemaining.forEach((id, minutes) -> {
            int old = target.findTask(id).orElseThrow().remainingMinutes();
            if (old != minutes) {
                changes.put(id, List.of(old, minutes));
            }
        });

        // Tüm doğrulamalar geçti: şimdi her istasyona kaydet.
        router.stations().forEach((type, station) -> {
            boolean isTarget = type == scenario.targetStation();
            station.applyRecovery(after.get(type), isTarget ? newRemaining : Map.of(),
                    isTarget ? scenario.outageMinutes() : 0);
        });

        return new RecoveryReport(plan.planId(), plan.strategyName(), scenario.name(), scenario.targetStation(),
                target.outageRemainingMinutes(), before, currentQueues(router), changes, plan.affectedOrderIds());
    }

    private static Map<StationType, List<String>> plannedQueues(RecoveryPlan plan, StationRouter router) {
        Map<StationType, List<PlannedTaskEntry>> byStation = new EnumMap<>(StationType.class);
        for (PlannedTaskEntry entry : plan.plannedTasks()) {
            KitchenTask live = router.findTask(entry.taskId()).orElseThrow(() ->
                    invalid("A task in the plan no longer exists in the kitchen: " + entry.taskId()));
            if (!live.isPending()) {
                throw invalid("Task " + live.taskId() + " is " + live.status()
                        + "; only tasks that have not started can be reordered.");
            }
            if (live.stationType() != entry.stationType()) {
                throw invalid("Task " + live.taskId() + " belongs to " + live.stationType()
                        + "; it cannot move to " + entry.stationType() + ".");
            }
            if (!live.orderId().equals(entry.orderId()) || live.tableNumber() != entry.tableNumber()) {
                throw invalid("The order/table of task " + live.taskId() + " does not match the live kitchen.");
            }
            byStation.computeIfAbsent(entry.stationType(), ignored -> new ArrayList<>()).add(entry);
        }

        Map<StationType, List<String>> result = new EnumMap<>(StationType.class);
        router.stations().forEach((type, station) -> {
            List<String> planned = byStation.getOrDefault(type, List.of()).stream()
                    .sorted(Comparator.comparingInt(PlannedTaskEntry::newQueuePosition))
                    .map(PlannedTaskEntry::taskId).toList();
            for (KitchenTask pending : station.queuedTasks()) {
                if (!planned.contains(pending.taskId())) {
                    throw invalid("The plan has no position for waiting task "
                            + pending.taskId() + " at " + type + ".");
                }
            }
            result.put(type, planned);
        });
        return result;
    }

    private static Map<String, Integer> scaledRemaining(KitchenStation target, double multiplier) {
        Map<String, Integer> result = new LinkedHashMap<>();
        List<KitchenTask> unfinished = new ArrayList<>(target.activeTasks());
        unfinished.addAll(target.queuedTasks());
        for (KitchenTask task : unfinished) {
            if (task.remainingMinutes() == 0) {
                continue; // Hazırlığı bitmiş iş yeni kesinti veya yavaşlamadan etkilenmez.
            }
            try {
                int scaled = BigDecimal.valueOf(task.remainingMinutes()).multiply(BigDecimal.valueOf(multiplier))
                        .setScale(0, RoundingMode.CEILING).intValueExact();
                result.put(task.taskId(), scaled);
            } catch (ArithmeticException overflow) {
                throw invalid("The new time for task " + task.taskId() + " exceeds the supported range.");
            }
        }
        return result;
    }

    private static Map<StationType, List<String>> currentQueues(StationRouter router) {
        Map<StationType, List<String>> result = new EnumMap<>(StationType.class);
        router.stations().forEach((type, station) ->
                result.put(type, station.queuedTasks().stream().map(KitchenTask::taskId).toList()));
        return result;
    }

    private static KitchenOperationException invalid(String message) {
        return new KitchenOperationException(KitchenErrorCode.INVALID_PLAN, message);
    }
}
