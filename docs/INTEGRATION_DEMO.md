# Uçtan uca uygulama demosu

Bu rehber, tek bir `Main` oturumunda siparişin mutfağa ulaşmasını, mutfak görevlisinin sipariş üzerinde işlem yapmasını ve yöneticinin aksaklık için plan üretip açık onayla uygulamasını anlatır.

## Başlatma

JDK 21 ile depo kökünde:

```bash
./mvnw clean package
java -cp target/classes com.restaurant.app.Main
```

Windows PowerShell'de `./mvnw` yerine `\.\mvnw.cmd` kullanın. İlk çalıştırmada Maven bağımlılıklarını indirmek için ağ gerekir.

## Önerilen akış

1. **Örnek siparişleri hazırlayın.** Ana menüden `4` seçin. Uygulama Builder ve Decorator kullanan üç örnek siparişi üretir ve `OrderingService` ile canlı mutfağa gönderir. Bu yükleme oturum başına bir kez açıktır.
2. **Müşteri siparişini de deneyin.** Ana menüde `1` ile sipariş ekranını açın; menüden ürün seçin, isterseniz birden çok eklenti ekleyin, adet ve masa numarasını girip siparişi onaylayın. Sipariş, aynı canlı mutfak servisine kaydedilir. Ekrandan `0` ile ana menüye dönün.
3. **Canlı mutfağı görün.** Ana menüde `2`, mutfak ekranında `1` ile istasyon panosunu açın. Sipariş ekranında oluşturulan görevler burada görünür. Hazırlığı göstermek için bir görev kimliğini `2` ile başlatın, gereken mantıksal süreyi `6` ile ilerletin, ardından `3` ile hazır işaretleyin. Siparişteki tüm görevler hazır olmadan teslim edilemez; teslim için `4` seçin. Her ekran aynı sipariş durumunu okur.
4. **Aksaklığı prova edin.** Ana menüde `3` ile yönetici ekranını açın ve bir senaryo seçin. Prova mevcut mutfak snapshot'ını okur; normal FIFO ile TableSync ve LoadBalancing planlarını karşılaştırır. Bu aşamada canlı kuyruk değişmez.
5. **Onay sınırını gösterin.** Karşılaştırma sonrası `Y` ile plan seçimine geçin. Bir strateji seçin ve son `Apply to the live kitchen? (Y/N)` sorusunda `Y` girin. Uygulama aynı `KitchenFacade` örneğine onaylı planı gönderir. `N` veya `0` ile iptal ederseniz canlı mutfak değişmez.
6. **Sonucu doğrulayın.** Yönetici ekranından `0` ile ana menüye dönün; mutfak ekranında `1` ile yeni kuyruğu ve `8` ile son kurtarma özetini görün.

Sipariş ekranı `0` ile, mutfak ekranı `0` ile ve yönetici senaryo menüsü `0` ile çağıran ana menüye döner. Ana menüde `0` oturumu kapatır. Uygulama bellekte çalışır; yeni süreç başlatmak temiz bir mutfak oluşturur.

## Uygulama sınırları

- `Main` tek bir `Scanner`, `KitchenFacade` ve `CommandKitchenOperations` oluşturur. CLI ekranları aynı giriş akışını ve aynı mutfak durumunu paylaşır.
- Entegre mutfak ekranında geliştirme için kullanılan sahte onaylı plan ve sabit mutfak verisi seçenekleri kapalıdır. Kurtarma planı yalnızca simülasyon ekranında üretilir ve yönetici onayıyla uygulanır.
- Demo siparişleri ödeme almaz, kalıcı depolama kullanmaz ve gerçek restoran verisi değildir. Yeniden başlatınca siparişler silinir.
- Bu sürüm konsol uygulamasıdır; GUI, veritabanı, POS ve çok kullanıcılı eşzamanlı çalışma içermez.
- Proje rehberindeki sabit metrik tablosu algoritmaların tanımlı fixture için beklenen sonuçlarını verir. Main'in Builder ile ürettiği siparişler başka ürün/süreler kullandığından canlı demo metrikleri farklı olabilir.
