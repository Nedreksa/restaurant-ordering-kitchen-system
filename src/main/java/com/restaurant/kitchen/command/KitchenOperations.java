package com.restaurant.kitchen.command;

import java.util.List;

/**
 * Mutfak konsolunun kullandığı işlem yüzeyi (PROJECT_GUIDE bölüm 2).
 *
 * <p>Her metot bir {@link KitchenCommand} nesnesine çevrilir ve {@link CommandInvoker}
 * üzerinden çalıştırılır. Tüm metotlar başarıda kısa bir mesaj döndürür; iş kuralı
 * ihlalinde {@link com.restaurant.common.KitchenOperationException} fırlatır.</p>
 */
public interface KitchenOperations {

    String startTask(String taskId);

    String completeTask(String taskId);

    String deliverOrder(String orderId);

    String cancelOrder(String orderId);

    String advanceMinutes(int minutes);

    /** Bu yüzeyden çalıştırılan tüm komutların sıralı geçmişi. */
    List<CommandRecord> commandHistory();
}
