# Sunum senaryoları ve aksaklıkta izlenecek yol

Bu katalog Üye 3'ün Prova ve Kurtarma Modu için altı hazır örnek içerir. Örnekler beş istasyonun tamamına ve üç davranışa dağılır: geçici kesinti, yavaşlama ve kesintiden sonra yavaş toparlanma. Süreler/çarpanlar sunum verisidir; gerçek ekipman veya çalışan performansına ilişkin ölçüm değildir.

## Senaryo kataloğu

| Menü | Sorun ve model | Yöneticinin önerilen ilk adımı | Planlamada değerlendirilecek hedef |
|---|---|---|---|
| 1 | Fritöz arızası: 5 dk kesinti, çarpan 1 | Kesintiyi doğrulamak, yeni hazırlığı bekletmek, aktif işlerin kalanını korumak | Kızartmayı bekleyen masaların ana yemekleriyle hazır olma farkını azaltmak |
| 2 | Izgara ekibinde eksilme: kesinti yok, mevcut işlere 1.5 süre çarpanı | Ekip dağılımını ve yeni hızı doğrulamak, eski tahmini servis sözü gibi kullanmamak | Kısa iş önceliği ile masa senkronizasyonunu karşılaştırmak |
| 3 | Fırın arızası: 8 dk kesinti, çarpan 1 | Dönüş süresini doğrulamak, işi uygun olmayan başka istasyona taşımamak | Fırın ürününü bekleyen masaların diğer hazırlıklarını birlikte değerlendirmek |
| 4 | Soğuk hazırlık alanı kullanılamıyor: 4 dk kesinti, çarpan 1 | Alanın dönüş süresini doğrulamak, bu istasyonda yeni işi bekletmek | Aynı masanın sıcak ve soğuk ürünleri arasındaki farkı değerlendirmek |
| 5 | İçecek makinesi yavaş: kesinti yok, mevcut işlere 2.0 süre çarpanı | Yavaşlama oranını doğrulamak, ilgili masaları servis sorumlusuna bildirmek | İçecek kuyruğunun hızı ile masanın tamamlanmasını birlikte değerlendirmek |
| 6 | Fritöz kademeli toparlanıyor: 3 dk kesinti, sonra 1.5 süre çarpanı | Açılmayı doğrulamak, eski hazırlık hızının hemen geri geldiğini varsaymamak | Hem kapanmayı hem yavaş toparlanmayı hesaba katan alternatifleri karşılaştırmak |

Personel eksikliği, çalışan sayısını veya kapasiteyi değiştiren bir personel yönetim sistemi olarak uygulanmaz; ilk sürümde mevcut işlerin yavaşlamasıyla yaklaşık temsil edilir. Soğuk hazırlık örneği de stok tükenmesi veya malzeme alternatifi çözmez. Aynı anda birden fazla istasyonun kesilmesi ve yeni sipariş dalgası bu kataloğun kapsamı değildir.

## Kullanıcı ne görecek?

1. Yönetici listeden bir sorun seçer. Menü yanlış numara veya metin girişinde yeniden seçim ister.
2. Her seçimde taze bir KitchenSnapshot alınır. Bağımsız demo sabit örnek veri kullanır; Main entegrasyonunda `kitchenService::createSnapshot` verilebilir.
3. Sorun, istasyon, model varsayımı ve örnek parametreler gösterilir.
4. Doğrudan etki adayları, aynı masa/siparişin diğer işleri ve etkilenmeyen işler kimlik/ürün/masa bilgisiyle listelenir.
5. Mevcut ve senaryolu FIFO için siparişin kalan tamamlanma zamanı, ek gecikmesi ve toplu ölçütleri gösterilir. Etki adaylığı ile sayısal gecikme aynı kabul edilmez.
6. Etkilenen iş varsa senaryoya özel ilk adım, toparlanma hedefi ve kararın ödünleşimi gösterilir. Hedef istasyonda hazırlık işi yoksa gereksiz kesinti önerisi yerine müdahale etmeme mesajı verilir.
7. Kullanıcı başka senaryo seçerek karşılaştırmalı sunuma devam edebilir veya 0 ile çıkabilir.

Önerilen ilk adımlar işletme önerileridir. Menü istasyonu kapatmaz, personele görev atamaz, bildirim göndermez veya plan uygulamaz. Etki adaylığı ayrı listede, gecikme aynı görüntüden hesaplanan tabloda gösterilir. [Süre hesabı ve model geçişi](DURATION_ESTIMATES.md) varsayımları açıklar.

## Tam ürün davranışına bağlantı

Çalışan bölüm **seçim -> etki analizi -> normal/senaryolu FIFO süre tahmini -> müdahale yönlendirmesi**dir. Sonraki Strategy görevinde iki alternatif sıra aynı hesaplayıcıyla karşılaştırılacaktır. Yönetici açıkça onaylarsa senaryo/sıranın atomik uygulanması hedeflenir; bu onay ve canlı uygulama aşaması henüz uygulanmadı. RecoveryPlan için kalan P0 alanlarına bağlıdır.

Başarı, her soruna aynı sırayı otomatik dayatmakla ölçülmez: kısa işleri öne almak ortalamayı iyileştirirken bir masanın ürünleri arasındaki farkı artırabilir. Katalogdaki toparlanma hedefi önerisi ile hesaplanmış Strategy sonucu ayrı tutulur.

## Sunumda çalıştırma

Depo kökünde Java 21 ile:

```bash
./mvnw test
java -cp target/classes com.restaurant.simulation.cli.ScenarioPresentationDemo
```

Windows PowerShell'de ilk komut `.\mvnw.cmd test`tir. Etkileşimli demoda sırayla 1-6 ve çıkmak için 0 seçilir. Kısa sunumda 1, 5 ve 6; kesinti, yavaşlama ve birleşik aksaklığı gösterir.

Beş istasyonlu, on görevli fixture'da beklenen etki adayları:

| Senaryo | Doğrudan görevler | Aynı masa/siparişin diğer işleri | Etkilenen masalar |
|---|---|---|---|
| Fritöz kesintisi / kademeli toparlanma | F1, F2 | G1, G2, B1 | 1, 2 |
| Izgara yavaşlaması | G1, G2 | F1, F2, B1 | 1, 2 |
| Fırın kesintisi | O4, O5 | C4, B4 | 4, 5 |
| Soğuk hazırlık kesintisi | C3, C4 | B4, O4 | 3, 4 |
| İçecek yavaşlaması | B1, B4 | G1, F1, C4, O4 | 1, 4 |

Liste sırası StationType, aktif/bekleyen, kuyruk konumu ve kimlik kurallarına uyar. Bu fixture, PROJECT_GUIDE içindeki altı görevli zamanlama benchmark'ından ayrıdır. Eski ImpactAnalysisDemo beş görevli ilk örnek olarak çalışmaya devam eder.

## Geliştirme ve doğrulama kaydı

Devam branch'i `feature/uye3-07-scenario-playbooks`tir. Başlangıçta güncel origin/dev alındı; önceki ilk parça henüz dev'e birleşmediği için `9e34ba7` yalnızca bu yeni görev dalına fast-forward ile alındı. Main/dev üzerinde geliştirme veya merge yapılmadı. Eklerin incelemesi önceki Üye 3 dalına göre yapılır; ilk PR dev'e alındığında devam PR'ının tabanı dev'e taşınabilir.

Java 21 ile toplam 39 test geçti: ilk 25 kontrole ek olarak katalog kapsamı/eksik açıklama koruması, altı senaryonun anlamlı etkisi ve CLI seçim/EOF/yeniden deneme/taze görüntü kontrolleri. Altı seçenek bağımsız demo programında sırayla çalıştırıldı. Ortak DTO'lar, diğer üyelerin kodu ve Main değiştirilmedi.

OpenAI Codex bu katalog, CLI, testler ve açıklama taslağında destek sağlamıştır. Ekip sunumdan önce model varsayımlarını ve öneri/uygulama ayrımını açıklayabilmelidir.
