# Üye 3 — U3-04: Load balancing recovery strategy

Bu görev, aynı aksaklık için kısa işleri önce tamamlamayı deneyen ikinci somut `RecoveryPlanningStrategy`'yi tanımlar. Strategy sadece değişmez `KitchenSnapshot` üzerinde tahmin yapar; canlı servis veya kuyruk üzerinde yazma yapmaz. Her çıktı bekleyen görevler için yeni sıra ve tahmini zamanlar içeren, `approved=false` bir `RecoveryPlan`'dir.

## Sıralama kuralı

Her istasyon için mevcut bekleyen görevler bağımsız sıralanır. Anahtarlar sırasıyla:

1. Görevin kalan hazırlık dakikası, küçükten büyüğe.
2. Mevcut `queuePosition`, küçükten büyüğe.
3. `taskId`, sözlük sırasına göre.

Kesinti/yavaşlama modeli, `DurationEstimator` tarafından aynı senaryoya bağlı olarak uygulanır. Bir istasyon için tüm bekleyen işlerde aynı çarpan kullanıldığından sıra girdisi ham kalan süredir; zaman tahminleri ise senaryolu hesaplayıcıdan gelir. Farklı istasyonlar arasında iş taşınmaz. Aktif işler, READY geçmişi, kapasite ve istasyon atamaları korunur. `OrderPriority` sıralama kararı değildir.

## Beklenen sonuç ve ödünleşim

Başarı ölçütü yalnızca sıra üretmek değildir: önerinin metrikleri aynı snapshot ve senaryodaki **aksaklıkta FIFO** sonucu ile kıyaslanır. Plan gerekçesi ortalama açık sipariş tamamlanma beklemesinin ve en büyük masa içi hazır olma farkının iki değerini, değişim yönünü ve miktarını gösterir. Kısa işleri önce tamamlamak ortalamayı düşürürken uzun işlerin beklemesini veya aynı masadaki ürünlerin hazır olma farkını artırabilir; bu kayıp gizlenmez.

PROJECT_GUIDE bölüm 7'deki sabit senaryoda beklenen kuyruklar FRYER için `F2,F3,F1`, GRILL için `G3,G1,G2`'dir. Beklenen ortalama açık sipariş bitişi 13.33, en büyük masa farkı 13 dakikadır. Aksaklıkta FIFO karşılaştırması 15.33 ve 10 dakikadır. Sayılar demo girdisine özgüdür; algoritmanın her mutfakta iyileşeceği garantisi değildir.

## Girdi sözleşmesi ve önlenen hatalar

- Null snapshot/scenario/impact reddedilir; strateji adı ve amacı sabit, kullanıcıya gösterilebilir metindir.
- Senaryo, ImpactReport senaryosuyla eşleşmelidir.
- Raporun yakalama zamanı snapshot ile aynı olmalı; pozitif kalan süreli aktif/bekleyen görevlerin her biri üç etki grubundan tam birinde ve kaynak snapshot'takiyle aynı değerlerle yer almalıdır.
- Tamamlanmış veya READY işlerin etki raporuna yanlışlıkla eklenmesi reddedilir. READY kayıtları plan sırasına katılmaz.
- Her bekleyen görev sonuçta tam bir kere bulunmalı, tek istasyon içinde sıralar `0..n-1` olmalı ve zamanlar estimator çıktısından gelmelidir.
- Aynı kalan sürede mevcut sıra korunur; kimlik son deterministik bağlayıcıdır. Map/list dolaşım sırası sonucu değiştirmez.
- Herhangi bir tahmin/plan geçersizliği görünür hata olarak döner; sessiz FIFO'ya düşme veya yarım plan üretilmez.

## Kabul ölçütleri

- `RecoveryPlanningStrategy` uygulanır; strateji adı `Load balancing`, amacı kısa iş önceliğidir.
- Kuyruk dışındaki snapshot alanı değiştirilmez; aktif işler planın yeniden sıralanan görev listesine eklenmez.
- Normal servis kapasitesi, mevcut kesinti, senaryo kesintisi ve yavaşlama, ortak `DurationEstimator` davranışıyla uygulanır.
- Boş mutfakta geçerli, boş, sıfır metrikli ve onaysız plan üretilir.
- Aynı girdiler aynı plan sırası ve metrikleri üretir.
- Testler beklenen demo sırasını/ödünleşimini, aktif ve READY ayrımını, snapshot değişmezliğini, boş girdiyi, senaryo uyuşmazlığını, farklı snapshot zamanını ve eksik/yanlış etki raporunu kapsar.

## Sınır

Bu sınıf yalnızca öneri üretir. Birden çok Strategy çalıştırma/karşılaştırma, kullanıcı onayı, snapshot revision tekrar denetimi, atomik uygulama ve canlı mutfak komutlarına bağlama ayrı motor/entegrasyon görevleridir. Dev'e merge edilmiş kod dahi bu entegrasyonlar olmadan uçtan uca canlı servis senaryosu sağlamaz.
