package com.restaurant.kitchen.command;

import com.restaurant.common.KitchenOperationException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Command kalıbının invoker'ı: tüm mutfak komutlarını tek yoldan çalıştırır ve
 * başarılı/başarısız her denemeyi sırasıyla geçmişe yazar.
 *
 * <p>Başarısız komutun hatası kaydedildikten sonra çağırana aynen iletilir; böylece CLI
 * mesajı gösterebilir, testler hata koduna bakabilir.</p>
 */
public final class CommandInvoker {

    private final List<CommandRecord> history = new ArrayList<>();

    /**
     * Komutu çalıştırır ve sonucu geçmişe yazar.
     *
     * @return komutun başarı mesajı
     * @throws KitchenOperationException iş kuralı ihlalinde (kayıt yapıldıktan sonra)
     * @throws IllegalArgumentException  geçersiz girdide (kayıt yapıldıktan sonra)
     */
    public String execute(KitchenCommand command) {
        Objects.requireNonNull(command, "command null olamaz.");
        try {
            String message = command.execute();
            record(command, true, message, null);
            return message;
        } catch (KitchenOperationException e) {
            record(command, false, e.getMessage(), e);
            throw e;
        } catch (IllegalArgumentException e) {
            record(command, false, e.getMessage(), null);
            throw e;
        }
    }

    /** Tüm denemelerin değiştirilemez, sıralı listesi. */
    public List<CommandRecord> history() {
        return List.copyOf(history);
    }

    private void record(KitchenCommand command, boolean success, String message, KitchenOperationException error) {
        history.add(new CommandRecord(history.size() + 1, command.description(), success, message,
                error == null ? null : error.getErrorCode()));
    }
}
