package com.restaurant.kitchen.station;

import com.restaurant.common.KitchenErrorCode;
import com.restaurant.common.KitchenOperationException;
import com.restaurant.common.Order;
import com.restaurant.common.OrderItem;
import com.restaurant.common.StationType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Mutfaktaki istasyonları tutar ve yeni siparişin kalemlerini görev olarak
 * ilgili istasyon kuyruklarına dağıtır.
 *
 * <p>Dağıtım atomiktir: önce tüm kalemler doğrulanır, sorun yoksa görevler eklenir.
 * Herhangi bir hata durumunda hiçbir kuyruk değişmez.</p>
 */
public final class StationRouter {

    private final Map<StationType, KitchenStation> stations = new EnumMap<>(StationType.class);

    /**
     * @param capacities istasyon tipi ve kapasitesi; en az bir istasyon olmalıdır
     */
    public StationRouter(Map<StationType, Integer> capacities) {
        Objects.requireNonNull(capacities, "capacities null olamaz.");
        if (capacities.isEmpty()) {
            throw new IllegalArgumentException("En az bir istasyon tanımlanmalıdır.");
        }
        capacities.forEach((type, capacity) ->
                stations.put(type, new KitchenStation(type, Objects.requireNonNull(capacity, "capacity null olamaz."))));
    }

    /** Tüm istasyon tiplerini kapasite 1 ile açar. */
    public static StationRouter withAllStations() {
        Map<StationType, Integer> capacities = new EnumMap<>(StationType.class);
        for (StationType type : StationType.values()) {
            capacities.put(type, 1);
        }
        return new StationRouter(capacities);
    }

    /**
     * Siparişin her kalemini bir {@link KitchenTask} olarak kalemin istasyonuna ekler.
     *
     * @return oluşturulan görevler, sipariş kalemi sırasıyla
     * @throws KitchenOperationException STATION_UNAVAILABLE kalemin istasyonu mutfakta yoksa
     * @throws IllegalArgumentException  görev kimliği mutfakta zaten varsa
     */
    public List<KitchenTask> route(Order order) {
        Objects.requireNonNull(order, "order null olamaz.");
        List<KitchenTask> tasks = new ArrayList<>(order.items().size());
        Set<String> newIds = new HashSet<>();
        for (OrderItem item : order.items()) {
            if (!stations.containsKey(item.stationType())) {
                throw new KitchenOperationException(KitchenErrorCode.STATION_UNAVAILABLE,
                        "Mutfakta " + item.stationType() + " istasyonu yok; sipariş " + order.orderId()
                                + " kabul edilemez.");
            }
            KitchenTask task = KitchenTask.fromOrderItem(order.orderId(), order.tableNumber(), item);
            if (!newIds.add(task.taskId()) || findTask(task.taskId()).isPresent()) {
                throw new IllegalArgumentException("Görev kimliği zaten kullanılıyor: " + task.taskId());
            }
            tasks.add(task);
        }
        for (KitchenTask task : tasks) {
            stations.get(task.stationType()).enqueue(task);
        }
        return List.copyOf(tasks);
    }

    /** Teslim veya iptal edilen siparişin görevlerini tüm istasyonlardan çıkarır. */
    public int removeOrder(String orderId) {
        return stations.values().stream().mapToInt(station -> station.removeOrder(orderId)).sum();
    }

    public Optional<KitchenStation> station(StationType type) {
        return Optional.ofNullable(stations.get(type));
    }

    /** İstasyonlar, sabit enum sırasıyla (değiştirilemez). */
    public Map<StationType, KitchenStation> stations() {
        return Collections.unmodifiableMap(stations);
    }

    /** Görevi hangi istasyonda olursa olsun bulur. */
    public Optional<KitchenStation> stationOf(String taskId) {
        return stations.values().stream().filter(station -> station.contains(taskId)).findFirst();
    }

    public Optional<KitchenTask> findTask(String taskId) {
        return stationOf(taskId).flatMap(station -> station.findTask(taskId));
    }
}
