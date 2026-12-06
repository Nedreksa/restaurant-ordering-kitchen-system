# Üye 3 - Görev 07: senaryo ve etki analizi

Kaynak kart: [07 · İstasyon arızası senaryosu ve etkilenen siparişler](https://github.com/users/HilalHocaoglu/projects/4/views/1?pane=issue&itemId=318003188).

27 Kasım 2026 tarihinde panodan doğrulandı. Kartın açıklaması boştu; bu ilk parçanın kapsamı mevcut PROJECT_GUIDE bölüm 2, 3 ve 5'e göre kartta yazıldı. İlk çalışma dalı `feature/uye3-07-disruption-impact`, başlangıç sürümü `origin/dev` üzerindeki `d02cf76`dır.

## Bu parçada çalışan davranış

- ScenarioCatalog beş istasyona dağılan altı hazır senaryo sunar ve özel senaryo oluşturur. [Senaryo kataloğu ve müdahale rehberinde](SCENARIOS.md) her sorunun varsayımı ve izlenecek yol vardır.
- Süre negatif olamaz; çarpan sonlu ve en az 1 olmalıdır. Sıfır kesinti ve çarpan 1 geçerli etkisiz senaryodur.
- ImpactAnalyzer yalnızca KitchenSnapshot alır. KitchenService, canlı kuyruk veya başka üyenin somut sınıfına bağımlılığı yoktur.
- Hedef istasyonun pozitif kalan süreli, READY olmayan işleri doğrudan etki adayıdır. Aynı masa veya siparişin diğer istasyonlardaki bitmemiş işleri dolaylı etki/senkronizasyon adayıdır. Kalan bitmemiş işler etkilenmeyen gruptadır.
- Hazır veya kalan hazırlık süresi sıfır olan görevler üç hazırlık grubuna da dahil edilmez. Siparişin teslim durumu mevcut snapshot'ta yoktur; teslim/iptal edilmiş görevleri snapshot'a almama sorumluluğu mutfak modülündedir.
- Etki adaylığı gecikme miktarı veya daha kötü müşteri deneyiminin kanıtı değildir. Bunlar süre hesabı/plan karşılaştırması ile sonraki görevlerde ölçülecektir.
- Sıra; StationType sırası, aktif/bekleyen, queuePosition ve taskId üzerinden belirlenir. Girdi map/list iterasyon sırasına göre değişmez. Girdi koleksiyonları değiştirilmez; çıktı listeleri değişmezdir.
- Tekrarlanan görev kimliği, yanlış istasyondaki görev veya aynı siparişin farklı masalarda görünmesi anlaşılır hata ile reddedilir.

## Çalıştırma

Java 21 ile depo kökünde:

```bash
./mvnw test
java -cp target/classes com.restaurant.simulation.cli.ImpactAnalysisDemo
```

Altı senaryoyu seçerek göstermek için `java -cp target/classes com.restaurant.simulation.cli.ScenarioPresentationDemo` çalıştırılır. Bu menü etki raporu, normal/senaryolu FIFO süre tahmini ve senaryoya özel işletme önerilerini sunar; canlı mutfakta işlem gerçekleştirmez. Yeni süre hesabı ve ortak model geçişi [ayrı notta](DURATION_ESTIMATES.md) açıklanır.

Windows'ta ilk komut `.\mvnw.cmd test` olarak çalıştırılır; Java komutu aynıdır.

Örnek çıktı:

```text
PROVA / ETKİ ANALİZİ: Fritöz 5 dakika devre dışı
Doğrudan etki adayları: [F1, F2]
Aynı masa/siparişin diğer işleri: [G1, G2]
Etkilenmeyen hazırlık işleri: [C3]
Etkilenen masalar: [1, 2]
Bu adım gecikme hesabı veya plan uygulaması yapmaz.
```

Bu küçük etki fixture'ında F1 aktiftir, F2 bekler ve masa 3 yalnızca salata ister. PROJECT_GUIDE bölüm 7'deki altı görevli strateji benchmark'ından farklıdır; strateji benchmark'ındaki süre tablosunu doğruladığını iddia etmez.

## Doğrulama ve kalan işler

İlk parçada toplam 25, senaryo kataloğunda 39 ve süre hesabı devamında 72 test geçti. Kapsam; etki analizi ve CLI kontrollerine ek olarak aktif işler, paralel kapasite, mevcut kesinti, yavaşlama/yuvarlama, geçmiş READY zamanları ve sayısal gecikmeyi kapsar. Demo programları ayrıca çalıştırıldı.

İlk iki parça common DTO imzalarını değiştirmedi; süre hesabı parçası P0'nun snapshot/zamanlama alanlarını ekleyip tüm mevcut çağrı noktalarını taşıdı. RecoveryPlan kaynak revision'ı/senaryosu ve tutarlılık sözleşmesi eklendi. `TableSyncRecoveryStrategy` ve `LoadBalancingRecoveryStrategy` ayrı görev dallarında uygulanıp `dev`'e birleştirildi. Karşılaştırma motoru, uygulama/CLI entegrasyonu ve onaylı canlı mutfak uygulaması sonraki işlerdir. Ana Main henüz tam uçtan uca senaryoya bağlanmamıştır.

## Branch akışı

Hilal her yeni görev için güncel `origin/dev`den yeni bir görev dalı açar; main/dev üzerinde geliştirme veya commit yapmaz. Değişiklikler önce görev dalına push edilir, ekip entegrasyonu için dev hedefli PR açılır. main'e teslim sürümü, ekip incelemesinden sonra alınır. Bu görevde main/dev'e merge yapılmaz.

Bu görevde OpenAI Codex; pano/kod incelemesi, senaryo ve etki analizi uygulaması, testler ve bu açıklamada destek sağlamıştır. Ekip bu kodun kurallarını ve testlerini açıklayabilmelidir.
