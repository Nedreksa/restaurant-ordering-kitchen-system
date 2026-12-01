# Süre hesabı: normal ve aksaklık altındaki FIFO

Bu görev, 07 numaralı etki analizi kartının sayısal gecikme bölümünü ve 08 numaralı Strategy kartının süre hesabı bağımlılığını hazırlar. Kuyruk sırası değiştirilmez. İki kurtarma Strategy'si ve onaylı canlı uygulama bu görevde uygulanmaz.

Branch: `feature/uye3-07-duration-estimates`. Önce güncel origin/dev alındı, ardından henüz birleşmemiş önceki Üye 3 çalışması yalnızca yeni görev dalına fast-forward ile alındı. Bu PR, `feature/uye3-07-scenario-playbooks` üzerine kurulur. Main/dev üzerinde geliştirme veya merge yapılmaz.

## Bu adım neden gerekli?

Bir işin aksaklık adayı olması siparişin gerçekten geciktiğini kanıtlamaz. Siparişin başka bir ürünü zaten daha geç bitiyor olabilir. Artık aynı görüntüden iki FIFO tahmini hesaplanır: mevcut durum (var olan kesinti dahil) ve yeni senaryo eklenmiş durum. Siparişin ek gecikmesi ikinci tamamlanma zamanı eksi birincisidir.

Örnek: ızgara ürünü 3 yerine 5 dakikada bitse de aynı siparişin fritöz ürünü 8 dakikada bitiyorsa sipariş hâlâ 8 dakikada tamamlanır. Doğrudan etki adayı olan ürün ile sipariş gecikmesi ayrı gösterilir.

## Ortak sözleşme geçişi (P0 - zamanlama bölümü)

Bu PR `common` alanında değişiklik içerir ve ekip incelemesine sunulur. Depodaki tüm çağrı noktaları/test fixture'ları birlikte taşınmıştır. Yeni alanları gizlice sıfır kabul eden eski constructor overload'u eklenmemiştir.

```java
new KitchenTaskSnapshot(taskId, orderId, tableNumber, itemName,
        stationType, status, remainingMinutes, queuePosition, readyAtMinute);
new StationSnapshot(stationType, operational, capacity,
        queuedTasks, activeTasks, outageRemainingMinutes, readyTasks);
new KitchenSnapshot(capturedAt, stations, revision, simulatedMinute);
```

- `revision`: canlı durumdaki başarılı değişikliklerle mutfak modülünün artıracağı sürüm. Salt okunur hesap bunu artırmaz. Bu alanın eklenmesi tek başına eski plan reddini uygulamış sayılmaz.
- `simulatedMinute`: açıkça verilen mantıksal saat. Duvar saati `capturedAt` üzerinden hazırlık süresi türetilmez.
- `outageRemainingMinutes`: istasyonun mevcut kalan kesintisi. Negatif olamaz; operational ancak bu değer 0 iken true olabilir. Dönüş süresi bilinmeyen kapanmaya rastgele süre atanmaz.
- `readyTasks` ve `readyAtMinute`: hazırlanmış ürünün geçmiş hazır olma anını taşır. READY kalan süre 0 ve zaman damgası zorunludur; zaman görüntünün mantıksal saatini aşamaz. Diğer durumlarda readyAtMinute null'dır.
- Kuyrukta yalnızca QUEUED/DELAYED, aktifte yalnızca IN_PROGRESS, hazır listesinde yalnızca READY bulunur. Bekleyen işin süresi pozitiftir. IN_PROGRESS kalan süre 0, MarkReady komutunu bekleyen tamamlanmış hazırlığı temsil edebilir.
- Aktif iş sayısı kapasiteyi aşamaz. Kuyruk konumları ve aktif listedeki konumlar ayrı ayrı 0'dan başlayan kesintisiz kümelerdir; liste iterasyon sırasına güvenilmez. Mutfak snapshot üretirken konumları bu şekilde düzenler.
- Yanlış istasyon, yinelenen görev kimliği ve aynı siparişin farklı masalarda görünmesi artık ortak modellerde reddedilir. READY, aktif veya bekleyen listesine karıştırılamaz.
- DisruptionScenario artık tüm modüller için sonlu ve en az 1 çarpan zorunluluğu taşır; NaN/sonsuz doğrudan constructor'da da reddedilir.

Bu geçiş P0'nun zamanlama kısmıdır. RecoveryPlan kaynak revision'ı/senaryosu ve yapısal metrik-plan tutarlılığı sonraki Üye 3 ortak sözleşme görevinde eklenmiştir. KitchenService'in bu sözleşmeyi canlı kuyruğa uygularken yapacağı tam görev kümesi, kapasite, eski revision ve atomik kayıt doğrulamaları hâlâ plan uygulama işinin kapsamındadır; bu belgede uygulanmış gibi sunulmaz. Sipariş tutarı/adet kuralları ayrı ortak sipariş işidir.

## Hesap kuralları

1. Her istasyon kapasitesi kadar eşzamanlı hazırlık yapabilir. Kullanılmayacak boş kapasite için gereksiz slot nesnesi oluşturulmaz.
2. Aktif işler, bekleyen işlerden önce kendi slotlarını tutar. Başlamış iş bölünmez veya kuyruğun arkasına taşınmaz. Hesap yalnızca kalan hazırlık bölümünü gösterir.
3. Bekleyen işler queuePosition sırasıyla en erken boşalan slota atanır; eşitlikte slot numarası kullanılır. İstasyon değiştirme yoktur.
4. Mevcut ve yeni kesinti aynı prova anında saymaya başladığı için kullanılabilir başlangıç `max(mevcut kalan kesinti, yeni kesinti)` olur. Başka istasyona ek kesinti/çarpan uygulanmaz.
5. Hedef istasyonun her bitmemiş işinde yeni kalan süre `ceil(kalan * çarpan)`dır. Ondalıklı girdiyi BigDecimal ile işleyerek örneğin `100 * 1.1` için yanlışlıkla 111 dakika üretmek engellenir. Her görev ayrı yuvarlanır ve aynı provada yalnızca bir kez ölçeklenir.
6. Sıfır kalan aktif iş ve READY ürün yeni kesintiden dolayı yeniden hazırlanmaz. READY ürünün başlangıç zamanı bilinmediği için uydurulmaz; TaskTiming içinde null olur. Geçmiş bitiş, görüntüye göre negatif/0 dakika olabilir.
7. Pozitif hazırlık, bitiş zamanı ve gelecekteki mutlak mantıksal saat desteklenen int dakika aralığını aşarsa kontrollü hata döner; süre sarıp negatif hale gelmez.
8. Tahmin, personelin hazır işleri hemen alıp uygun sıradaki işi başlatacağı varsayımını taşır. Gerçek komutlar mutfak modülüne aittir. Tahmin canlı iş başlatmaz, zaman ilerletmez veya hazır işaretlemez.

Kapasite 2 örneği: aktif işler 8 ve 3 dakika; kuyruktaki işler sırayla 2 ve 4 dakika olsun. İlk kuyruk işi 3-5, ikincisi 5-9 arasında planlanır. 8 dakika süren aktif işin yerini daha kısa iş almaz.

Birleşik senaryo örneği: aktif kalan 3, bekleyen 3 dakika; kesinti 2 dakika ve çarpan 1.5 ise görevler 2-7 ve 7-12 arasında tamamlanır. İlk hazırlık süresi baştan başlatılmaz.

## Ölçütlerin anlamı

- Sipariş tamamlanması: o siparişin en geç biten ürününe kadar şu andan sonra kalan dakika. Siparişin oluşturulmasından beri geçen süre değildir.
- Masa tamamlanması: o masadaki açık siparişlerin en geç bitişi.
- Ortalama: bitmemiş siparişlerin kalan tamamlanma sürelerinin aritmetik ortalaması. Tamamen READY siparişler hazırlık ortalamasına dahil edilmez.
- Masa içi fark: açık siparişlerin ürünleri arasında en erken ve en geç hazır olma farkı. Aynı açık siparişte önceden hazır olmuş ürünler de dahil edilir. Tek ürünlü masada fark 0'dır.
- Örnek: görüntü dakikası 10, bir ürün dakika 2'de hazır olmuş, diğeri 10 dakika sonra bitecekse fark 18 dakikadır (mutlak 20 - 2). Yalnızca yeni bitişleri karşılaştırmak bu beklemeyi gizlerdi.
- Boş mutfak veya yalnızca tamamen hazır siparişler: hazırlık bekleme ölçütleri 0. Hedef istasyon yoksa yeni senaryo etkisi 0. Etkisiz senaryo mevcut tahmini değiştirmez.

DurationEstimate değişmez kaynak snapshot'ı taşır. DisruptionComparison, aynı sürüm numarasına güvenmekle yetinmez; iki tahminin tam kaynak görüntülerinin eşitliğini de kontrol eder. Normal ve aksaklıklı hesap ayrı anlarda alınan görüntülerle karşılaştırılmaz.

## Çalıştırma ve doğrulama

```bash
./mvnw test
java -cp target/classes com.restaurant.simulation.cli.ScenarioPresentationDemo
```

Sunum menüsünde 1-6 ve çıkış için 0 seçilir. Her seçimde tek bir yeni snapshot okunur, iki hesap o aynı nesneden yapılır. Windows'ta test komutu `.\mvnw.cmd test`tir.

On görevli sunum fixture'ında kontrol edilen sonuçlar:

| Senaryo | Ortalama kalan tamamlanma | En büyük masa içi fark |
|---|---|---|
| Mevcut FIFO | 8.60 dk | 6 dk |
| Fritöz 5 dk kesinti | 10.60 dk | 11 dk |
| Izgara 1.5 yavaşlama | 9.80 dk | 6 dk |
| Fırın 8 dk kesinti | 11.80 dk | 10 dk |
| Soğuk hazırlık 4 dk kesinti | 9.80 dk | 6 dk |
| İçecek 2.0 yavaşlama | 9.60 dk | 7 dk |
| Fritöz 3 dk kesinti + 1.5 yavaşlama | 11.60 dk | 13 dk |

PROJECT_GUIDE içindeki altı görevli ayrı benchmark için normal FIFO 31/3 dk, senaryolu FIFO 46/3 dk; en büyük farklar 5 ve 10 dk olarak testle doğrulanmıştır. Strateji satırları hâlâ sonraki görev için beklenen hedeflerdir.

Bu görev sonunda 72 test başarılıdır (önceki 39 + 33 yeni kontrol; parametreli örnekler dahil). Yeni testler aynı anda aktif işler/boş kapasite, kesintilerin örtüşmesi, kalan süre, ondalıklı yuvarlama, geçmiş READY ürünü, boş mutfak, taşma, tutarsız görüntü ve sipariş gecikmesinin başka ürün tarafından maskelenmesini kapsar. Ayrıca 36 küçük deterministik kapasite/kesinti kombinasyonunda kapasite aşımı ve negatif ek gecikme üretilmediği kontrol edilir. Altı menü seçeneği ayrıca demo programında çalıştırılmıştır.

OpenAI Codex bu model geçişi, hesaplayıcı, testler ve açıklamada destek sağlamıştır. Takımın özellikle kalan süre/aktif iş ayrımını, paralel slot hesabını ve örnek metrikleri açıklayabilmesi gerekir.
