# Restaurant Ordering & Kitchen Management System

Java 21 + Maven + JUnit 5 ile geliştirilen konsol tabanlı restoran sipariş ve mutfak yönetim sistemi.

Projenin ayırt edici özelliği **Prova ve Kurtarma Modu**: yönetici canlı mutfağın değişmez görüntüsünde bir aksaklığı dener, normal ve aksaklık altındaki kuyrukları iki kurtarma stratejisiyle karşılaştırır, seçtiği senaryoyu ve planı açık onayla uygular. Karşılaştırma, hızlanan ve daha fazla bekleyen masaları gerekçeleriyle gösterir.

## Uygulama akışı ve geliştirme durumu

`Main` sipariş, mutfak ve yönetici ekranlarını tek bir bellek içi oturumda başlatır. Üç ekran aynı gerçek `KitchenFacade` örneğini kullanır: müşteri siparişi mutfağa gider, prova canlı mutfağın salt okunur görüntüsünü alır, yönetici açık onay verirse seçilen plan aynı mutfağa uygulanır. Uygulama menüsünden sunum siparişleri de yüklenebilir; bu siparişler `OrderDirector` ve `OrderingService` üzerinden gerçek mutfağa gönderilir. **GUI yoktur; arayüz konsoldur.**

Çalışan akış ve adım adım demo için [uçtan uca demo rehberine](docs/INTEGRATION_DEMO.md) bakın. [İngilizce, 10 dakikayı aşmayan video kayıt akışı](docs/VIDEO_PRESENTATION_SCRIPT.md) üç konuşmacı için zaman planı ve ekran adımları içerir. [Senaryo rehberi](docs/simulation/SCENARIOS.md), [süre hesabı/model geçişi](docs/simulation/DURATION_ESTIMATES.md), [karşılaştırma CLI sözleşmesi](docs/simulation/TASK_10.md) ve [onay akışı](docs/simulation/TASK_11.md) modül ayrıntılarını açıklar. Kalıpların sınıf eşlemesi ve UML diyagramları [proje rehberinin 8. bölümünde](docs/PROJECT_GUIDE.md); problem, uygulama gerekçesi, alternatif ve trade-off açıklamaları [tasarım dokümanında](docs/design/PATTERN_EXPLANATIONS.md) bulunur.

**Kodlamadan önce [proje geliştirme rehberini](docs/PROJECT_GUIDE.md) okuyun.** Bu belge ürün kapsamını, üç modülün sınırlarını, süre/fiyat/durum kurallarını, P0 ortak sözleşme revizyonunu, iki planlama algoritmasını, sayısal demo verisini ve kabul ölçütlerini belirler.

| Modül | Sorumluluk | Kalıplar |
|---|---|---|
| `com.restaurant.ordering` | Menü, eklentiler, sepet ve doğrulanmış sipariş | Decorator, Builder |
| `com.restaurant.kitchen` | Canlı istasyon kuyrukları, yaşam döngüsü, komutlar ve plan uygulama | State, Command |
| `com.restaurant.simulation` | Salt okunur prova, etki hesabı, alternatif planlar ve yönetici onayı | Strategy |
| `com.restaurant.common` | Paylaşılan sözleşmeler ve değişmez modeller | Ekipçe yönetilir |
| `com.restaurant.app` | Main üzerinden tek oturum, ortak servisler ve sunum siparişleri | Uygulama bileşimi |

İlk sürüm tek süreçte bellek içi veriyle çalışır. Ödeme, POS, veritabanı ve gerçek kimlik doğrulama kapsam dışıdır. Süreler örnek veriyle üretilen tahminlerdir.

## İlk kurulum

1. JDK 21 kurun; `java --version` ile kontrol edin.
2. Git kurun, GitHub collaborator davetini kabul edin.
3. Depoyu klonlayıp güncel ana dala geçin:

```bash
git clone https://github.com/Nedreksa/restaurant-ordering-kitchen-system.git
cd restaurant-ordering-kitchen-system
git switch main
```

Maven'ı ayrıca kurmak gerekmez; Wrapper depodadır. İlk çalıştırmada Maven/bağımlılık indirmeleri için ağ gerekir.

## Derleme, test ve çalıştırma

macOS/Linux:

```bash
./mvnw clean test
./mvnw clean package
java -cp target/classes com.restaurant.app.Main
```

Windows PowerShell:

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd clean package
java -cp target/classes com.restaurant.app.Main
```

Testler; ortak model kurallarını, sipariş oluşturma/özelleştirmeyi, sipariş durum geçişlerini, mutfak komutlarını, kesinti tahminlerini, kurtarma stratejilerini ve onay/revision kurallarını kapsar. Ayrıca `Main` üzerinden sipariş, yönetici provası, açık plan onayı ve mutfak ekranının tek oturumda aynı servisle çalıştığını doğrulayan bir entegrasyon testi vardır. Testler Maven Wrapper ile `./mvnw clean test` komutunda çalışır.

BUILD SUCCESS derleme/test sonucudur; tüm hedef özelliklerin tamamlandığını göstermez. Geliştirme sırasında geçen kabul senaryolarını PR'da belirtin.

## Dal ve paket kuralları

- `main` dalına doğrudan push yapılmaz; değişiklikler PR ile gider. Güncel uzak depoda `dev` dalı bulunmadığından PR tabanı `main` olmalıdır.
- Modül dalları: `feature/uye1-ordering`, `feature/uye2-kitchen`, `feature/uye3-simulation`; kısa iş dalları bu alan adlarını temel alabilir.
- Herkes kendi modül paketinde ve ilgili testlerinde çalışır. Başka modülün somut sınıfına bağımlılık kurulmaz.
- `common`, `app` ve ortak doküman değişiklikleri aynı anda çakışacak biçimde yapılmaz; ekip koordinasyonuyla ayrı PR açılır. Common sözleşmesi ekipçe değerlendirilmeden değiştirilmez.
- P0 snapshot zamanlama revizyonu bu görevde eklendi; ortak constructor değişiklikleri ekipçe birlikte alınmalıdır. RecoveryPlan ve sipariş kuralları için kalan P0 işleri ilgili özelliklerden önce tamamlanır. Test fixture/stub'larıyla modüller paralel çalışır.

Yeni özellik dalı:

```bash
git switch main
git pull --ff-only origin main
git switch -c feature/uyeX-modul
```

Her oturumda kendi özellik dalınızdayken güncel main değişikliklerini alın:

```bash
git fetch origin
git merge origin/main
```

Küçük değişikliklerle ilerleyin, ilgili testleri çalıştırın ve PR açıklamasında sonuçları yazın. Commit örnekleri: `feat(ordering): ...`, `test(kitchen): ...`, `fix(simulation): ...`, `docs: ...`. PR şablonundaki kabul ölçütlerini ve common değişikliği kontrolünü doldurun.

## Demo ve teslim hedefi

Önerilen demo; özelleştirilmiş sipariş, istasyon yönlendirmesi, siparişin hazırlanıp teslim edilmesi, aksaklık provası, dört plan karşılaştırması, iptal ve yönetici onayı sonrası aynı mutfak kuyruğunun değişmesini kapsar. Eski revision için planın reddi `KitchenFacade` sınırında korunur; sabit fixture ve beklenen sayılar [rehberde](docs/PROJECT_GUIDE.md) bulunur.

Son teslim 10 Aralık 2026; ekip içi son kontrol 9 Aralık. Beş kalıbın problem/rol/sınıf eşleme tablosu, trade-off açıklamaları, genel class diagram ve kalıp başına sequence diagram depo dokümantasyonunda yer alır. Anlamlı birim testleri ile uygulama giriş noktasını sınayan entegrasyon testi bonus değerlendirmesini destekler; puan garanti edilmez. Ekip final teslimden önce dokümanları son kodla karşılaştırmalı, ekipte kullanılan bütün AI araçlarını amaçlarıyla beyan etmeli ve tüm üyelerin konuştuğu en çok 10 dakikalık İngilizce liste dışı YouTube videosunu hazırlamalıdır; kalan teslimler [rehberdeki kontrol listesinde](docs/PROJECT_GUIDE.md) izlenir.
