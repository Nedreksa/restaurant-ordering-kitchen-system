package com.restaurant.kitchen.queue;

import com.restaurant.common.StationType;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Uygulanan kurtarma planının değişmez özeti; konsolda fark raporu için kullanılır.
 *
 * @param planId                 uygulanan plan
 * @param strategyName           planı üreten strateji
 * @param scenarioName           uygulanan aksaklık senaryosu
 * @param targetStation          senaryonun hedef istasyonu
 * @param outageMinutes          uygulama sonrası hedef istasyonun kalan kesinti süresi
 * @param queueBefore            istasyon başına bekleyen görev sırası, uygulamadan önce
 * @param queueAfter             istasyon başına bekleyen görev sırası, uygulamadan sonra
 * @param remainingChanges       süresi değişen görevler: görev kimliği → [eski, yeni] dakika
 * @param affectedOrderIds       planın etkilenmiş saydığı siparişler
 */
public record RecoveryReport(
        String planId,
        String strategyName,
        String scenarioName,
        StationType targetStation,
        int outageMinutes,
        Map<StationType, List<String>> queueBefore,
        Map<StationType, List<String>> queueAfter,
        Map<String, List<Integer>> remainingChanges,
        List<String> affectedOrderIds
) {
    public RecoveryReport {
        Objects.requireNonNull(planId, "planId null olamaz.");
        Objects.requireNonNull(strategyName, "strategyName null olamaz.");
        Objects.requireNonNull(scenarioName, "scenarioName null olamaz.");
        Objects.requireNonNull(targetStation, "targetStation null olamaz.");
        queueBefore = copyQueues(queueBefore);
        queueAfter = copyQueues(queueAfter);
        Map<String, List<Integer>> changes = new LinkedHashMap<>();
        Objects.requireNonNull(remainingChanges, "remainingChanges null olamaz.")
                .forEach((id, values) -> changes.put(id, List.copyOf(values)));
        remainingChanges = Collections.unmodifiableMap(changes);
        affectedOrderIds = List.copyOf(affectedOrderIds);
    }

    /** Bekleyen sırası değişen istasyonlar, sabit enum sırasıyla. */
    public Set<StationType> reorderedStations() {
        return queueAfter.keySet().stream()
                .filter(type -> !queueAfter.get(type).equals(queueBefore.get(type)))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(StationType.class)));
    }

    private static Map<StationType, List<String>> copyQueues(Map<StationType, List<String>> source) {
        Map<StationType, List<String>> copy = new EnumMap<>(StationType.class);
        Objects.requireNonNull(source, "queue map null olamaz.").forEach((type, ids) -> copy.put(type, List.copyOf(ids)));
        return Collections.unmodifiableMap(copy);
    }
}
