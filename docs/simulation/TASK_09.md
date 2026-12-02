# Üye 3 — U3-05: Recovery strategy comparison engine

## Amaç

Tek bir immutable `KitchenSnapshot` ve aynı `DisruptionScenario` için dört görünümü üret: normal FIFO, aksaklıkta FIFO, `TableSyncRecoveryStrategy` ve `LoadBalancingRecoveryStrategy`. Strateji planlarını aksaklıkta FIFO'ya göre karşılaştır. Normal FIFO yalnızca aksaklığın etkisini gösterir; strateji kazanımı onunla karıştırılmaz.

Bu görev prova hesaplar. Canlı `KitchenService` çağrısı yapmaz, plan onaylamaz, kuyruk veya sipariş durumunu değiştirmez.

## Yeni bileşenler

- `RecoverySimulationEngine`: constructor ile verilen `List<RecoveryPlanningStrategy>` listesini kullanır. Somut Strategy sınıflarına koşul zinciriyle bağlanmaz.
- `PlanComparisonResult`: kaynak snapshot/senaryo, tek `ImpactReport`, normal FIFO, aksaklıkta FIFO ve isimle sıralı strateji sonuçlarını değişmez olarak taşır.
- `StrategyComparison`: onaysız `RecoveryPlan` ile FIFO'ya göre sipariş, masa, ortalama bekleme, en büyük masa farkı ve son bitiş değişimlerini taşır.

## Hesap sözleşmesi

1. Etki raporu tam olarak bir kez, verilen snapshot ve senaryo için hesaplanır.
2. Normal FIFO `DurationEstimator.estimate(snapshot)`; aksaklıkta FIFO aynı estimator'ın verilen senaryolu sürümüdür.
3. Her Strategy aynı `snapshot`, `scenario` ve `impact` nesneleriyle çağrılır.
4. Tüm planlar `RecoveryPlan.validateFor` ile aynı revision, senaryo ve ad için doğrulanır; `approved=false` zorunludur.
5. Bir Strategy adı ve amacı boş olamaz, karşılaştırma listesindeki adlar benzersiz ve çalışma boyunca sabit olmalıdır. Constructor boş Strategy listesi ve null elemanları reddeder.
6. Plan yalnızca snapshot'taki bekleyen görevlerin her birini tam bir kez içermelidir. Aktif/READY görevler eklenemez; taskId, orderId, tableNumber ve stationType kaynak snapshot ile eşleşmelidir. Her istasyonun yeni kuyruk konumları `0..n-1` kesintisiz olmalıdır.
7. Her plan tahmini yeniden ortak `DurationEstimator` ile hesaplanır. Başlangıç/bitiş saatleri, sipariş/masa süreleri, ortalama bekleme ve en büyük masa farkı yeniden hesaplanan değerlerle uyuşmuyorsa tüm karşılaştırma hata verir; kısmi sonuç dönmez.
8. Aynı snapshot ve senaryo içindeki normal baseline, aksaklık baseline, etki raporu ve plan kaynakları eşleşmelidir.
9. Strateji farkları `strateji sonucu - aksaklıkta FIFO` olarak hesaplanır. Negatif bekleme/fark/bitiş değişimi daha iyi, pozitif değişim daha kötüdür. Ortalama bekleme ve masa senkronizasyonu farklı amaçlardır; tek bir otomatik kazanan ilan edilmez.
10. Sipariş/masa bazlı fark haritaları immutable ve anahtara göre sıralıdır. Strateji listesi sırası sonuç sunumunu değiştirmez.

## Hata durumlarında koruma

- Null/boş girdiler ve mükerrer Strategy adları işlem başlamadan reddedilir.
- Strategy başka snapshot/senaryo için, onaylı veya yanlış isimli plan döndürürse reddedilir.
- Eksik/tekrarlı/fazla görev, başka istasyona taşınmış iş, yanlış masa/sipariş, kesintili sıra konumu veya uydurma tahmin/metrik yakalanır.
- Tahmin aritmetiği taşması `DurationEstimator` üzerinden kontrollü hata olarak yayılır.
- Hiçbir başarısızlıkta kısmi `PlanComparisonResult` dışarı verilmez ve canlı duruma yazılmaz.
- Boş mutfak ve etki oluşturmayan 0 dakika/1 çarpan senaryosu geçerli kalır; her plan sıfır ölçümlü ve onaysızdır.

## Kapsam dışı / sonraki parça

CLI menüsünde senaryo seçimi, tablo gösterimi ve onay/iptal akışı ayrı entegrasyon işidir. Planın `KitchenService`'e uygulanması, eski revision kontrolü, atomik değişiklik ve idempotency ayrı canlı uygulama işidir. Bu sınıf bunların hiçbirini çağırmaz.

## Dal bağımlılığı

Bu motor yalnızca `RecoveryPlanningStrategy` sözleşmesine bağımlıdır ve en az bir stratejiyle çalışır. Diğer Strategy sınıfları henüz `dev`'de değilse motor mevcut Strategy'lerle kullanılabilir; yeni strateji `dev`'e alındığında constructor listesine eklenir. Bu nedenle U3-04'ün açık PR #8'i bu değişikliğin derlenmesi veya kendi PR'ının `dev`'i hedeflemesi için önkoşul değildir. Geliştirme dalı güncel `origin/dev` tabanından açılır; `main`/`dev` üzerinde yerel geliştirme yapılmaz.
