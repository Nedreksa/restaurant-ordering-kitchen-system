# Proje geliştirme rehberi

Restaurant Ordering and Kitchen Management System | Karar sürümü: 1 | 27 Kasım 2026

> Bu belge geliştirme ve teslim için tasarım sözleşmesidir. Üye 3 ilerlemesi [görev 07](simulation/TASK_07.md), [süre hesabı](simulation/DURATION_ESTIMATES.md), [karşılaştırma CLI'ı](simulation/TASK_10.md) ve [onay akışı](simulation/TASK_11.md) notlarında izlenir. `Main`, sipariş, mutfak ve yönetici CLI ekranlarını tek bir `KitchenFacade` ve tek `Scanner` ile bağlar. Siparişler gerçek mutfak servisine gider; simülasyon aynı mutfağın değişmez görüntüsünden plan üretir; uygulama yalnızca açık yönetici onayından sonra gerçekleşir. Adım adım kullanım [uçtan uca demo rehberindedir](INTEGRATION_DEMO.md). Eksik ortak alanlar kopya DTO veya sessiz varsayımlarla aşılmaz.

## 1. Ürün ve kapsam

Müşteri ürününü özelleştirip sipariş verir; mutfak ürünleri istasyonlarda hazırlar. Projenin ayırt edici özelliği **Prova ve Kurtarma Modu**dur: yönetici mevcut mutfağın değişmez görüntüsünde bir aksaklığı dener, müdahalesiz sonucu iki alternatif planla karşılaştırır ve bir planı açıkça onaylayarak uygular. Ekran hangi masanın kazandığını, hangisinin daha fazla beklediğini ve nedenini gösterir. Evrensel bir "en iyi plan" iddiası kurulmaz.

İlk sürüm: Java 21, Maven Wrapper, JUnit 5, tek süreçte bellek içi veri ve CLI. Üç kullanıcı akışı vardır: müşteri, mutfak çalışanı ve yönetici. Bunlar demo menüleri olarak ayrılır; gerçek kimlik doğrulama sistemi değildir. Başlangıç demosu GRILL, FRYER ve COLD_PREP kullanır; mevcut diğer StationType sabitleri korunur. İstasyon kapasitesi en az 1'dir; hesaplayıcı birden fazla paralel slotu destekler, ana demo kapasite 1 ile açıklanır.

Ödeme, POS, harici servis, veritabanı, çok restoran, yapay zekâ tahmini ve gerçek zamanlı çok kullanıcılı çalışma ilk sürüm kapsamı dışındadır. Örnek fiyat ve süreler demo verisidir. Tahminler kesin servis garantisi değildir. Yeniden sıralama ürünün istasyonunu değiştiremez; fritöz işi ızgaraya taşınmaz.

## 2. Paketler ve paralel çalışma

| Alan | Sorumluluk ve dışa açılan yüzey | Bağımsız geliştirme yöntemi |
|---|---|---|
| `ordering` | Menü, Decorator, sepet, OrderBuilder, OrderingService, OrderingCliHandler | Testte siparişi kaydeden KitchenService stub'ı |
| `kitchen` | Tek canlı veri kaynağı; istasyonlar, State, Command, KitchenService uygulaması ve KitchenCliHandler | Sabit Order verileri ile test |
| `simulation` | Senaryo, etki analizi, süre hesabı, iki Strategy, karşılaştırma ve SimulationCliHandler | Değişmez KitchenSnapshot fixture'ı ve çağrı sayan KitchenService stub'ı |
| `common` | Paylaşılan arayüzler, enum'lar, değişmez modeller ve ortak hata sözleşmesi | P0 tek PR; sonraki değişiklikler ekipçe değerlendirilir |
| `app` | Main, tek Scanner, servislerin bağlanması, sunum siparişi yükleme | Composition root; modül iş mantığı içermez |

Hiçbir iş modülü diğer iş modülünün somut sınıflarını import etmez. `Main` tek gerçek `KitchenFacade` oluşturur ve bunu `OrderingService`, `KitchenCliHandler` ve `RecoveryPlanApprovalService` ile paylaşır. `OrderingService` siparişi bu mutfağa gönderir; `RecoverySimulationEngine` aynı mutfaktan değişmez görüntü alır. Onay servisi planı yine aynı mutfak sözleşmesine iletir. `Main` kullanıcılardan tek `Scanner` alır ve her CLI ekranına aynı örneği verir. Canlı mutfak listeleri dışarı açılmaz.

Her CLI işleyicisi `run(Scanner input, PrintStream output)` yüzeyi sunar. Scanner'ı Main oluşturur; işleyiciler kapatmaz. CLI sayı/metin hatalarını yakalar; hesaplayıcılarda System.in/out kullanılmaz. Mutfak CLI'ı kendi paketindeki KitchenOperations yüzeyini kullanır: `startTask(taskId)`, `completeTask(taskId)`, `deliverOrder(orderId)`, `cancelOrder(orderId)`, `advanceMinutes(minutes)`. Bunlar Command nesnelerine devredilir. KitchenService'in mevcut dört metodu korunur.

```mermaid
flowchart LR
  Main --> OrderingCliHandler
  Main --> KitchenCliHandler
  Main --> SimulationWorkflowCliHandler
  OrderingCliHandler --> OrderingService
  OrderingService --> KitchenService
  SimulationWorkflowCliHandler --> SimulationCliHandler
  SimulationWorkflowCliHandler --> RecoveryPlanApprovalCliHandler
  SimulationCliHandler --> RecoverySimulationEngine
  RecoverySimulationEngine --> KitchenService
  RecoveryPlanApprovalCliHandler --> RecoveryPlanApprovalService
  RecoveryPlanApprovalService --> KitchenService
  KitchenCliHandler --> CommandKitchenOperations
  CommandKitchenOperations --> KitchenFacade
  KitchenService --> KitchenFacade
  KitchenCliHandler --> KitchenFacade
  KitchenFacade --> LiveKitchen[Canlı mutfak ve durumlar]
```

Bu akış `Main` içindeki uygulama bileşimidir. Sunum siparişleri `OrderDirector` ve `OrderingService` üzerinden gerçek mutfağa yüklenir; mutfak ekranındaki sahte onaylı plan komutu uygulamanın ana akışında kapalıdır. Stub'lar test kaynaklarında kalır; uygulama başlangıcı gerçek `KitchenFacade` kullanır. Bu belge kişilere görev atamaz.

## 3. Ortak veri ve zaman kuralları

- Kimlikler boş olamaz, baştaki/sondaki boşluklar temizlenir. `orderId` sistem genelinde, `itemId` ve `taskId` kendi türlerinde benzersizdir. Bir sipariş kalemi bir mutfak görevi üretir; görev o kalemin tüm adedini temsil eder. Yeniden gönderilen orderId reddedilir, ikinci görev oluşturulmaz.
- MenuItem fiyatı eklentiler dahil **bir adet** içindir. `OrderItem.totalPrepTimeMinutes = menuItem.getPrepTimeMinutes() * quantity`; bir kalem ilk sürümde seri bir hazırlık paketi kabul edilir. Adet 2, birim süre 6 ise toplam süre 12'dir. Toplama/çarpma taşması reddedilir. P0'da mevcut testin adet 2 / süre 6 verisi bu kurala göre düzeltilir.
- `OrderItem.stationType`, `menuItem.getStationType()` ile aynı olmalıdır. Decorator istasyonu değiştirmez. Aynı uygun eklenti tekrar eklenebilir; fiyat/süre her eklemede birikir. Uygun olmayan ürün/eklenti eşleşmesi reddedilir.
- `Order.totalPrice = sum(menuItem.getPrice() * quantity)`; tutarı Builder hesaplar, model tutarsız dış girdiyi reddeder. TRY demo para birimidir; BigDecimal kullanılır, iki ondalıklı fiyat verisi kabul edilir ve tutar sayısal karşılaştırılır. Negatif tutar reddedilir.
- Bir MenuItem arayüzü tek başına değişmezliği garanti etmez. BaseMenuItem ve somut decorator'lar final alanlar ve değişmez eklenti listeleri kullanır. Sipariş gönderilirken ürün bilgileri dondurulur; sonradan katalog/sepet değişmesi siparişi değiştirmez.
- Sürelerin birimi tam dakikadır. `simulatedMinute`, demo sıfırlanmasından itibaren mantıksal saattir. Zaman yalnızca AdvanceTimeCommand ile ilerler; Thread.sleep ve duvar saatine bağlı hesap yoktur. LocalDateTime kayıt/gösterim içindir.
- Tahmini plan başlangıç/bitiş değerleri snapshot anına göre **göreli dakikadır**: 0 şimdi, 5 beş dakika sonra. Kuyruk konumları istasyon başına 0'dan başlar ve kesintisizdir. Map iterasyon sırasına güvenilmez; eşitlikler sabit istasyon sırası, eski kuyruk konumu ve taskId ile çözülür.
- Koleksiyonlar savunmacı kopyalanır. Snapshot'ta canlı KitchenTask referansı bulunmaz. İstasyon map anahtarı ve iç stationType eşleşir; görevler doğru istasyonda ve yalnızca bir listede yer alır; aktif görev sayısı kapasiteyi aşmaz.

### P0: ortak sözleşme revizyonu

Tablodaki sözleşmeler `main` üzerindeki uygulama koduyla karşılaştırılmıştır. Snapshot, senaryo ve recovery-plan doğrulamaları ortak constructor'larda uygulanır. Sipariş Builder'ı toplam fiyat ve adet çarpımlı hazırlık süresini üretir; modeller temel alanları doğrular. Modeller `OrderItem.stationType` değerinin ürün istasyonuyla, satır süresinin `birim süre × adet` ile veya `Order.totalPrice` değerinin satır toplamıyla eşleştiğini ayrıca zorlamaz. Ayrıntılı süre kuralları [süre hesabı notundadır](simulation/DURATION_ESTIMATES.md).

| Model | Alan / kural | Durum |
|---|---|---|
| KitchenSnapshot | `long revision`, `int simulatedMinute`; negatif olamaz | Uygulanmış ve main'de |
| StationSnapshot | Kesinti, kapasite ve görev listesi/durum/konum doğrulaması | Uygulanmış ve main'de |
| KitchenTaskSnapshot | `readyAtMinute`; READY ve diğer durumlar için zaman tutarlılığı | Uygulanmış ve main'de |
| DisruptionScenario | Sonlu çarpan ve `loadMultiplier >= 1` | Uygulanmış ve main'de |
| RecoveryPlan | `sourceRevision`, senaryo, metrik/görev tutarlılığı ve onaysız başlangıç | Uygulanmış ve main'de |
| Order / OrderItem | Pozitif masa/adet/süre, temel değişmezlik; Builder toplam ve adetli süreyi hesaplar | Kısmen uygulanmış; ürün-istasyon ve model düzeyindeki adet-süre tutarlılığı ayrıca ele alınmalı |

`operational`, `outageRemainingMinutes == 0` ile tutarlı tutulur. Başlanmamış iş QUEUED veya DELAYED listesinde, başlamış iş IN_PROGRESS listesinde, tamamlanmış ama henüz teslim edilmemiş iş readyTasks içindedir. READY kalanı 0'dır. Bekleyen işin kalanı pozitiftir; IN_PROGRESS kalan süre 0, MarkReady komutunu bekleyen tamamlanmış hazırlık olabilir ve yeni kesintiyle tekrar gecikmez. Teslim/iptal edilen siparişin görevlerini planlama snapshot'ından çıkarma sorumluluğu mutfak modülündedir.

Common'a `KitchenOperationException` ve İngilizce hata kodları eklenir: `DUPLICATE_ORDER`, `UNKNOWN_ORDER`, `UNKNOWN_TASK`, `INVALID_TRANSITION`, `STATION_UNAVAILABLE`, `INVALID_PLAN`, `STALE_PLAN`, `PLAN_NOT_APPROVED`, `PLAN_ALREADY_APPLIED`. Mesajı CLI anlaşılır biçimde gösterir. Yapısal constructor hatalarında IllegalArgumentException kullanılabilir; beklenen kullanıcı hatasında uygulama kapanmaz.

## 4. Durum geçişleri ve Command

| Sipariş durumu | İzin verilen değişiklik |
|---|---|
| PLACED | İlk görev gerçekten başlayınca PREPARING; hiçbir görev başlamadıysa CANCELLED |
| PREPARING | Tüm kalemler hazır olduğunda READY |
| READY | Teslim komutuyla DELIVERED |
| DELIVERED / CANCELLED | Son durum; değişiklik reddedilir |

Sipariş durumu yalnızca mutfak modülünde State nesneleriyle yönetilir. Enum'lar görüntüleme/veri taşımak içindir. Kalem düzeyi QUEUED veya DELAYED -> IN_PROGRESS -> READY ilerler. DELAYED, istasyonun kesinti nedeniyle henüz başlayamadığı iş anlamındadır. Kesintiye yakalanmış aktif iş IN_PROGRESS kalır, kalan süresi korunur ve istasyon düzelene kadar ilerlemez. Başlamış iş başka istasyona taşınmaz veya başka işin arkasına konmaz. V1'de kısmi iptal/iade yoktur.

Command sınıfları: StartPreparationCommand, MarkReadyCommand, DeliverOrderCommand, CancelOrderCommand, AdvanceTimeCommand, ApplyRecoveryPlanCommand. KitchenCommand.execute() receiver'a doğrulanmış eylemi iletir; CommandInvoker başarılı/başarısız işlem geçmişini tutar. State geçiş kurallarını receiver üzerinden uygular. Undo/redo kapsam dışıdır; Command'ın amacı eylemleri tek biçimde çalıştırmak ve izlemektir.

Başlatma yalnızca çalışan istasyondaki sıradaki bekleyen görev ve boş kapasite için mümkündür. MarkReady yalnızca IN_PROGRESS ve kalan süre 0 iken çalışır. AdvanceTime yalnızca başlamış işlerin kalanını azaltır ve kesinti sayacını ilerletir; bekleyen işi otomatik başlatmaz. Bir kesinti aralık içinde biterse yalnızca kesinti sonrası dakikalar aktif hazırlıktan düşer. Hazır işin ayrılması ve sıradaki işin başlaması açık komutlarla yapılır. Tahminler personelin hazır işleri hemen tamamlayıp sıradakini başlatacağı varsayımını kullanır.

## 5. Prova, süre hesabı ve stratejiler

Sunum için beş istasyona dağılan altı hazır kesinti/yavaşlama/birleşik senaryo [senaryo rehberinde](simulation/SCENARIOS.md) tanımlıdır. CLI seçim, etki analizi ve normal/senaryolu FIFO tahminlerini gösterir. [DurationEstimator](simulation/DURATION_ESTIMATES.md), masa senkronizasyonu ve kısa iş önceliklendirme Strategy'leri, dört yönlü karşılaştırma motoru ve salt okunur karşılaştırma CLI'ı uygulanmıştır. [U3-07 onay handler'ı](simulation/TASK_11.md) seçilmiş plan için açık seçim/onay ve `KitchenService`'e iletim kapısını sağlar. `Main` bu bileşenleri aynı `KitchenFacade` üzerinde birleştirir; atomik uygulama mutfak servisinde, onay akışı yönetici ekranındadır.

DisruptionScenario, snapshot anında başlayan ek kesintiyi ve hedef istasyondaki mevcut bitmemiş işlerin süre çarpanını belirtir. `outageMinutes >= 0`, sonlu `loadMultiplier >= 1` olmalıdır; 0 dakika / 1 çarpan geçerli etkisiz senaryodur. Yeni süre `ceil(remainingMinutes * loadMultiplier)` olur; her senaryo uygulamasında bir kez hesaplanır. Bu çarpan gelecekte verilecek siparişlere otomatik uygulanmaz. Mevcut kesinti ile yeni kesinti aynı anda başladığından toplam kapalı süre toplanmaz, `max(outageRemainingMinutes, outageMinutes)` alınır. `TableSyncRecoveryStrategy` her istasyondaki bitişik bekleyen görevleri takas ederek en büyük masa içi hazır olma farkını, sonra ortalama beklemeyi, sonra son bitişi sözlük sırasıyla düşürür; 50 iyileştirme turuyla sınırlı deterministik yerel aramadır. Aktif işler ve istasyon atamaları değişmez.

DurationEstimator, her istasyonu `capacity` adet slot ile hesaplar. Slotlar istasyon yeniden açılma zamanında kullanılabilir olur. Aktif işler sabit kabul edilir ve uygun slotların ilk bölümünü işgal eder; bekleyen işler seçilmiş sırayla en erken boşalan slota atanır. Eşit slot bitişinde slot numarası kullanılır. Hedef dışı istasyonlarda ek çarpan uygulanmaz. İki istasyon birbirine kaynak aktaramaz.

Karşılaştırmada aynı snapshot'tan dört sonuç üretilir: **normal FIFO** (yeni senaryo yok), **aksaklıkta FIFO** (yeni senaryo var, müdahale yok), **TableSync**, **LoadBalancing**. İyileşme metni aksaklıkta FIFO'ya göre hesaplanır. Böylece arızanın zararı ile yeniden sıralamanın kazancı birbirine karışmaz.

| Strateji | Kesin V1 algoritması | Ödünleşim |
|---|---|---|
| LoadBalancingRecoveryStrategy | Her istasyonda bekleyen işleri hesaplanan süreye göre kısa iş önce sıralar; eşitlikte eski sıra ve taskId. Aktif işler sabittir. | Kısa işleri hızlandırabilir; uzun sipariş ve masa içi fark büyüyebilir. İstasyonlar arası fiziksel yük aktarmaz. |
| TableSyncRecoveryStrategy | Senaryolu FIFO'dan başlar. Her adımda her istasyon kuyruğundaki bitişik iki bekleyen işi takas eden adayları değerlendirir. Önce en büyük masa içi hazır olma farkını, sonra ortalama sipariş tamamlanma süresini, sonra son bitişi azaltan adayı seçer. Eşit adayda sabit görev kimliği sırası kullanılır. Üç ölçütün sözlük sıralamasında kesin iyileşme yoksa durur; en çok 50 tur (adlandırılmış sabit) çalışır. | Yerel arama yöntemidir; küresel optimum garantisi yoktur. Farkı azaltırken ortalama süreyi artıran bir adım seçebilir. |

`LoadBalancingRecoveryStrategy` ve `TableSyncRecoveryStrategy` aynı değişmez snapshot'tan tahmin üretir; ikisi de canlı kuyruğu değiştirmez ve `approved=false` plan döndürür. Load balancing plan gerekçesi kendi ölçülen etkisini aksaklıkta FIFO ile kıyaslar; masa farkı kötüleşirse bunu da açıkça yazar. İki stratejinin uygulama ve karşılaştırma kapsamı [strateji görev notunda](simulation/TASK_08.md) izlenir.

Stratejiler yalnızca kuyruk sırası üretir; yapay bekletme, aktif işi bölme ve istasyon değiştirme yapmaz. Aynı sonuca varırlarsa bu açıkça gösterilir; farklı çıktı üretmek için veri oynanmaz. `OrderPriority` v1'de kaydedilir/gösterilir; sıralama garantisi değildir. Öncelikli planlama gelecekte ayrı bir Strategy olabilir.

`RecoveryPlanningStrategy` yüzeyi: `String name()`, `String purpose()` ve `RecoveryPlan plan(KitchenSnapshot snapshot, DisruptionScenario scenario, ImpactReport impact)`. Her plan aynı snapshot revision'ını ve senaryoyu taşımalı, strateji adını eşlemeli ve `approved=false` olmalıdır. `RecoveryPlan.validateFor(...)` bu çıktıları motorun uygulama sınırında denetler. ImpactReport ve PlanComparisonResult simulation paketinde değişmez modellerdir. Motor stratejileri constructor ile `List<RecoveryPlanningStrategy>` olarak alır; yeni strateji için motorun koşul zinciri değiştirilmez. Süre tahmini ve metrik hesabı tek ortak simulation bileşeninden geçer.

Metrikler: sipariş tamamlanma süresi, o siparişin tüm bitmemiş görevlerinin en geç göreli bitişidir. `waitTimesByOrder` bu kalan süreyi taşır; `waitTimesByTable` masanın en geç sipariş bitişidir. averageWaitMinutes, bitmemiş siparişlerin tamamlanma sürelerinin aritmetik ortalamasıdır; sipariş yaşı değildir. Masa içi fark, açık siparişlerdeki ürünlerin en geç ve en erken **mutlak** hazır olma anlarının farkıdır; önceden READY olanlar readyAtMinute ile dahil edilir. maxTableSpreadMinutes bu farkların en büyüğüdür. Tek ürün farkı 0; boş mutfakta tüm toplu ölçüler 0'dır. Hesapta tam hassasiyet, ekranda iki ondalık kullanılır.

Etki raporu üç grubu ayrı tutar: hedef istasyonun bitmemiş işleri doğrudan etkilidir; aynı açık masa/siparişin diğer istasyon işleri senkronizasyon adayıdır; aday plan nedeniyle bitişi değişen diğer masalar ise yeniden sıralama etkisidir. Hazır ürün yeniden hazırlanmaz. İlgisiz masanın süresi uzuyorsa bu kayıp gizlenmez.

## 6. Onay ve canlı kuyruğa uygulama

1. createSnapshot canlı durumun kopyasını ve revision değerini alır. Her başarılı canlı değişiklik revision'ı artırır; snapshot almak ve prova artırmaz.
2. Motor snapshot üzerinde tüm sonuçları üretir; her RecoveryPlan `approved=false`, `sourceRevision=snapshot.revision` ve aynı scenario ile oluşturulur. Bu aşamada applyRecoveryPlan çağrılmaz.
3. CLI sıra değişimini, senaryoyu, kazanan/kaybeden masaları ve metrikleri gösterir. İptal hiçbir canlı değişiklik yapmaz. Plan kimliği motorun o karşılaştırmada ürettiği planlardan seçilir.
4. Açık onay planın approved kopyasını üretir. `approved` demo onay kapısıdır; gerçek kullanıcı yetkilendirmesi olarak sunulmaz.
5. KitchenService onayı, kaynak revision'ı, daha önce uygulanmış plan kimliklerini, tam görev kümesini, istasyonları, kapasiteyi, süreleri ve 0'dan başlayan kesintisiz sıra konumlarını doğrular. plannedTasks her bekleyen görevi tam bir kez içerir; aktif/READY görevleri sıraya koyamaz. Eksik, kopya ve başka istasyona taşınmış görev reddedilir.
6. Uygulama yeniden görüntü alınmasını gerektiren STALE_PLAN hatasını eski revision için döndürür. Arada yeni sipariş, hazırlık komutu veya zaman ilerlemesi olmuşsa plan sessizce yeniden yorumlanmaz. Uygulama öncesi simülasyonun yeniden yapılması istenir.
7. Geçici yeni kuyruklar ve senaryo etkileri hazırlanır; tamamı geçerliyse birlikte kaydedilir. Onay, **senaryoyu ve seçilen sırayı birlikte uygulamak** anlamına gelir: hedef istasyonun kesinti sayacı ve mevcut işlerin kalan süreleri de güncellenir. Aktif işlerin kimliği/sırası korunur. Ardından revision ve işlem geçmişi güncellenir. Herhangi bir hata canlı durumu aynı bırakır.

Tek süreçli CLI'da bu doğrulama/kayıt tek servis işlemidir. Gelecekte çok iş parçacığı eklendiğinde aynı sınır kilit veya transaction gerektirecektir. Planı yeniden uygulamak PLAN_ALREADY_APPLIED ile reddedilir; süre çarpanı ikinci kez uygulanmaz.

## 7. Sayısal demo ve kabul senaryosu

Karşılaştırma tablosunun sabit analiz fixture'ı: simulatedMinute=0, tüm işler QUEUED, üç masa için birer açık sipariş, iki istasyon kapasitesi 1. Bu tablo beklenen algoritma sonuçlarını açıklar; Main'deki `OrderDirector` sunum siparişleri farklı ürün ve süreler kullanır, bu nedenle canlı ekrandaki sayılar aynı olmak zorunda değildir. Main demo akışında müşteri ayrıca kendi sepetinden ürün ve eklenti seçebilir.

| İlk sıra | Masa 1 | Masa 2 | Masa 3 |
|---|---|---|---|
| FRYER: F1, F2, F3 | F1: 8 dk | F2: 2 dk | F3: 3 dk |
| GRILL: G1, G2, G3 | G1: 3 dk | G2: 7 dk | G3: 2 dk |

Senaryo: FRYER 5 dakika kapalı, loadMultiplier=1. Aşağıdaki sayılar belirtilen kurallarla hesaplanmış **beklenen demo sonuçlarıdır**, mevcut uygulamanın test çıktısı değildir.

| Sonuç | FRYER sırası | GRILL sırası | Ortalama sipariş bitişi | En büyük masa farkı | Son bitiş |
|---|---|---|---|---|---|
| Normal FIFO | F1,F2,F3 | G1,G2,G3 | 10.33 dk | 5 dk | 13 dk |
| Aksaklıkta FIFO | F1,F2,F3 | G1,G2,G3 | 15.33 dk | 10 dk | 18 dk |
| LoadBalancing | F2,F3,F1 | G3,G1,G2 | 13.33 dk | 13 dk | 18 dk |
| TableSync | F2,F1,F3 | G2,G1,G3 | 13.33 dk | 6 dk | 18 dk |

TableSync görev bitişleri F2=7, F1=15, F3=18; G2=7, G1=10, G3=12'dir. Masa farkları 5, 0 ve 6 olur. Bu örnekte iki strateji ortalamayı 2 dakika azaltır; TableSync en büyük farkı 4 dakika azaltırken LoadBalancing farkı 3 dakika büyütür. Bu sonuç, her veri setinde aynı iyileşmenin olacağı anlamına gelmez.

Sunum için Main'de Builder/Decorator kullanan gerçek bir sipariş verin veya bir defa sunum siparişlerini yükleyin. Mutfak ekranında aynı siparişlerin görevlerini açın, bir görevi başlatıp mantıksal zamanı ilerletin ve hazır/teslim akışını gösterin. Yönetici ekranında aksaklık seçip FIFO ve iki Strategy planını karşılaştırın; iptal edilirse canlı mutfak değişmez, onaylanırsa seçilen sıra ve aksaklık aynı `KitchenFacade` üzerinde uygulanır. Uygulamadan çıkıp yeniden başlatmak yeni bellek içi oturum oluşturur. Sabit fixture tablosundaki sayılar analiz referansıdır; sunum siparişleriyle canlı ekranda birebir aynı sonuç beklenmez. Ayrıntılı tuş/menü akışı [demo rehberinde](INTEGRATION_DEMO.md) bulunur.

| Kabul ID | Tekrarlanabilir kontrol | Beklenen sonuç |
|---|---|---|
| AC01 | Temiz klon, Java 21, README build/run adımları | Uygulama menüsü açılır; sipariş, mutfak ve yönetici ekranlarına girilip geri dönülebilir |
| AC02 | Ürün + iki eklenti, adet 2, pozitif masa | Doğru fiyat/süre, değişmez Order; mutfağa tek teslim |
| AC03 | Boş sepet / geçersiz eklenti / aynı orderId | Açıklayıcı hata; mevcut mutfak ve sepetin onaylanmamış verisi korunur |
| AC04 | Çok istasyonlu sipariş, ilk iş başlar / son iş hazır olur | PREPARING / READY; yalnızca READY teslim edilir |
| AC05 | PLACED -> DELIVERED veya kesintili istasyonda başlatma | İşlem reddi; durum, revision ve geçmiş bozulmaz |
| AC06 | Bölüm 7 fixture'ı, aynı snapshot ve senaryo iki kez | Aynı sıra, bitiş ve metrikler; yukarıdaki tabloyla eşleşme |
| AC07 | Prova ve ardından iptal | Canlı snapshot/revision aynı; apply çağrısı 0 |
| AC08 | Geçerli planı onayla ve uygula | Tam kuyruk + senaryo atomik uygulanır; apply çağrısı 1 |
| AC09 | Arada canlı değişiklik, sonra eski planı uygula | STALE_PLAN; yeni canlı durum korunur |
| AC10 | Onaysız/kopya/eksik görevli veya tekrar kullanılan plan | Reddedilir; kısmi kuyruk ve iki kez süre çarpılması yok |
| AC11 | Kapasite 2, aktif iş, önceden hazır iş | Aktif işler yeniden sıralanmaz; slot hesabı ve masa farkı doğrudur |
| AC12 | Boş mutfak / hedefte iş yok / 0 dakika ve çarpan 1 | Anlamlı bilgi, sıfır etki; gereksiz uygulama yok |
| AC13 | Negatif, NaN, sonsuz veya taşan süre/fiyat girdisi | Kontrollü red; uygulama çalışmaya devam eder |

## 8. Kalıplar, gerekçeler ve UML hedefi

Beş kalıbın projedeki somut kullanımı, seçilme nedeni, alternatifleri ve ödünleşimleri [Design Pattern Explanations and Trade-offs](design/PATTERN_EXPLANATIONS.md) belgesinde açıklanır. Aşağıdaki tablo kalıpların sınıf rollerini eşler; UML diyagramları ve mapping tablosunun son teslim sürümü ekipte ayrıca güncellenmelidir.

| Kalıp | Katılımcılar ve önerilen sınıflar | Somut problem, alternatif ve maliyet |
|---|---|---|
| Builder | Builder: OrderBuilder; Product: Order; optional Director: OrderDirector | Eksik/çok parametreli siparişi doğrular. Uzun constructor daha kısa ama çağıranın toplam/kimlik kurallarını tekrar etmesine neden olur. Ek builder sınıfı ve doğrulama gerektirir. |
| Decorator | Component: MenuItem; ConcreteComponent: BaseMenuItem; Decorator: MenuItemDecorator; ConcreteDecorator: CheeseDecorator, SauceDecorator | Eklenti birleşimlerini çalışma anında kurar. Kombinasyon başına alt sınıf patlamasını önler; yalnızca bir eklenti listesi daha basit olabilir. Sarmalayıcı zinciri ve uygunluk kontrolü maliyeti vardır. |
| State | Context: ManagedOrder; State: OrderState; ConcreteState: PlacedState, PreparingState, ReadyState, DeliveredState, CancelledState | Geçişlerin izinlerini her duruma toplar. Merkezi switch küçük sürümde basittir; yeni durumlarda merkezi bloğu büyütür. Daha çok sınıf ve kalem/sipariş eşgüdümü gerektirir. |
| Command | Command: KitchenCommand; ConcreteCommand: bölüm 4 sınıfları; Invoker: CommandInvoker; Receiver: KitchenFacade | CLI eylemini iş kuralından ayırır ve aynı yoldan geçmişe yazar. Doğrudan servis çağrıları daha az sınıftır; ortak yürütme/izleme tekrar eder. Her eylem için ek nesne vardır. |
| Strategy | Strategy: RecoveryPlanningStrategy; ConcreteStrategy: TableSyncRecoveryStrategy, LoadBalancingRecoveryStrategy; Context: RecoverySimulationEngine | Aynı senaryoda farklı hedefleri karşılaştırır. Tek sabit sıralayıcı daha basit ama hedef değiştirme karşılaştırmasını taşımaz. Ortak sonuç/ölçüt sözleşmesi ve deterministik test yükü vardır. |

Aşağıdaki sınıf diyagramı mimari taslaktır; constructor alanları bölüm 3'te tanımlanır. Final teslimde gerçek sınıf/metot adları ve ilişkilerle güncellenir.

```mermaid
classDiagram
  MenuItem <|.. BaseMenuItem
  MenuItem <|.. MenuItemDecorator
  MenuItemDecorator o-- MenuItem : wraps
  MenuItemDecorator <|-- CheeseDecorator
  MenuItemDecorator <|-- SauceDecorator
  OrderBuilder ..> Order : builds
  Order *-- OrderItem
  OrderItem --> MenuItem
  OrderingService --> KitchenService
  KitchenService <|.. KitchenFacade
  KitchenFacade *-- ManagedOrder
  ManagedOrder --> OrderState
  OrderState <|.. PlacedState
  OrderState <|.. PreparingState
  OrderState <|.. ReadyState
  OrderState <|.. DeliveredState
  OrderState <|.. CancelledState
  KitchenCommand <|.. StartPreparationCommand
  KitchenCommand <|.. ApplyRecoveryPlanCommand
  CommandInvoker --> KitchenCommand
  StartPreparationCommand --> KitchenFacade
  ApplyRecoveryPlanCommand --> KitchenFacade
  RecoverySimulationEngine --> KitchenService
  RecoverySimulationEngine --> RecoveryPlanningStrategy
  RecoveryPlanningStrategy <|.. TableSyncRecoveryStrategy
  RecoveryPlanningStrategy <|.. LoadBalancingRecoveryStrategy
  KitchenService ..> KitchenSnapshot
  RecoveryPlanningStrategy ..> RecoveryPlan
```

### Builder etkileşimi (hedef)

```mermaid
sequenceDiagram
  participant C as OrderingCliHandler
  participant B as OrderBuilder
  participant O as Order
  C->>B: tableNumber / addItem / notes
  C->>B: build()
  B->>B: doğrula, kimlik/süre/toplam hesapla
  B->>O: new Order(...)
  O-->>B: değişmez sipariş
  B-->>C: Order
```

### Decorator etkileşimi (hedef)

```mermaid
sequenceDiagram
  participant B as OrderBuilder
  participant S as SauceDecorator
  participant C as CheeseDecorator
  participant M as BaseMenuItem
  B->>S: getPrice()
  S->>C: getPrice()
  C->>M: getPrice()
  M-->>C: temel fiyat
  C-->>S: temel + peynir
  S-->>B: temel + peynir + sos
```

### State etkileşimi (hedef)

```mermaid
sequenceDiagram
  participant K as KitchenFacade
  participant M as ManagedOrder
  participant P as PlacedState
  participant R as PreparingState
  K->>M: ilk kalem başladı
  M->>P: startPreparation(context)
  P->>M: transitionTo(PreparingState)
  M->>R: status()
  R-->>M: PREPARING
```

### Command etkileşimi (hedef)

```mermaid
sequenceDiagram
  participant C as KitchenCliHandler
  participant I as CommandInvoker
  participant S as StartPreparationCommand
  participant K as KitchenFacade
  C->>I: execute(command)
  I->>S: execute()
  S->>K: startTask(taskId)
  K->>K: durum/istasyon/kapasite doğrula, kaydet
  K-->>S: sonuç veya iş kuralı hatası
  S-->>I: sonuç
  I->>I: işlem geçmişine kaydet
  I-->>C: anlaşılır sonuç
```

### Strategy etkileşimi (hedef)

```mermaid
sequenceDiagram
  participant C as SimulationCliHandler
  participant E as RecoverySimulationEngine
  participant K as KitchenService
  participant S as RecoveryPlanningStrategy
  C->>E: compare(scenario)
  E->>K: createSnapshot()
  K-->>E: değişmez snapshot + revision
  loop her kayıtlı strateji
    E->>S: plan(snapshot, scenario, impact)
    S-->>E: RecoveryPlan approved=false
  end
  E-->>C: normal FIFO, aksaklık FIFO, alternatifler
  opt yönetici açıkça onaylar
    C->>E: approveAndApply(planId)
    E->>K: applyRecoveryPlan(approvedCopy)
    K-->>E: atomik başarı veya gerekçeli red
  end
```

## 9. Uygulama sırası ve tamamlanma ölçütü

Tarihler ekip içi hedeftir; resmi son teslim **10 Aralık 2026**. Hedef kayarsa önce yeni özellikler çıkarılır; normal sipariş ve prova/onay senaryosu korunur. Kişi/assignee ataması yapılmamıştır.

| İç hedef | Çıktı | Bağımlılık / Done ölçütü |
|---|---|---|
| 28 Kasım | P0 ortak model revizyonu, örnek Order/Snapshot ve sözleşme testleri | Üç modül aynı imzalarla derlenebilir; bölüm 3 belirsizlikleri kapanır |
| 30 Kasım | Menü/sepet/Builder/Decorator; Kitchen State/Command; simulation estimator/fixture | Her modül kendi test verisiyle çalışır; diğer somut modüle import yok |
| 2 Aralık | Normal sipariş entegrasyonu ve iki Strategy | AC02-06; Main gerçek mutfak servisini üç CLI'a bağlar |
| 4 Aralık | Karşılaştırma, onay, revision ve atomik uygulama | AC07-10; kazanan ve kaybeden masalar görünür |
| 6 Aralık | Tam demo ve sınır durumları | AC01-13; kapasite/aktif/READY durumu dahil |
| 8 Aralık | Gerçek kodla eşleşen tasarım raporu ve İngilizce video provası | Beş kalıp tablosu, sınıf + beş sequence, trade-off ve AI beyanı |
| 9 Aralık | Son iç kontrol, liste dışı video ve teslim bağlantıları | Temiz klon, <=10 dk video, üç üye konuşur; bağlantı erişimi kontrol edilir |

Bir kartın Done olması: belirtilen davranış çalışır, ilgili anlamlı test geçer, public sözleşme/Javadoc günceldir, en az bir ekip arkadaşı PR'ı inceler, demo veya rapor değişikliği varsa belge de güncellenir. PR gövdesinde kabul ID'leri ve gerçekten çalıştırılan komut/sonuç bulunur. Çalıştırılmayan test geçmiş gibi yazılmaz. CI kurulana kadar Checks yokluğu başarı kanıtı sayılmaz.

## 10. Ders teslimi ve AI kullanım kaydı

Bu kontrol listesi hocanın `Design_Patterns-Term_Project-CSE351.pdf` yönergesindeki koşulları takip eder; ekip rehberindeki tercihleri resmi şart gibi sunmaz. Yönerge en az üç kalıp ister; bu proje beş kalıp hedefler. GUI zorunlu değildir. Anlamlı birim testleri isteğe bağlı bonus kapsamındadır; ekip bu projede kritik davranışları test etmeyi seçmiştir.

- [ ] Çalışan kaynak kod, kurulum/build/run README'si ve erişilebilir depo veya ZIP.
- [ ] Proje amacı, kullanıcı etkileşimleri ve gerçek çalışan özelliklerle uyumlu tasarım dokümanı.
- [ ] Her kalıbın problemi, participant rolleri, somut sınıfları, alternatifleri ve maliyeti.
- [ ] Bir genel sınıf diyagramı ve kullanılan her kalıp için bir sequence diagram.
- [ ] İngilizce, en çok 10 dakika, YouTube'da liste dışı video; problem, kalıplar ve canlı demo.
- [ ] Üç ekip üyesinin her biri kendi bölümünü anlatır; herkes sunulan tasarım/kodu açıklayabilir.
- [ ] Kullanılan AI araçları ve kullanım amaçları gerçeğe uygun biçimde yazılır.
- [ ] Kaynak kod, tasarım dokümanı ve video bağlantısı 10 Aralık 2026 teslimine hazırdır.

Bu rehberin hazırlanmasında **OpenAI Codex**; mevcut iskeletin incelenmesi, sözleşme kararlarının önerilmesi, örnek demo hesabı ve doküman taslağında destek sağlamıştır. Bu kayıt, ekip tarafından henüz yapılmamış kod incelemesi/testi yapılmış gibi göstermez. Ekip final raporuna sonradan kullandığı araçları ve kullanım alanlarını ekler; önerileri değerlendirip uyguladığı kararları kendisi doğrular. Taslak UML, çalışan kodun yerine teslim edilmez.
