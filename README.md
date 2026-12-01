# Restaurant Ordering & Kitchen Management System

Java 21 + Maven + JUnit 5 ile geliştirilen konsol tabanlı restoran sipariş ve mutfak yönetim sistemi.

Projenin ayırt edici özelliği **Prova ve Kurtarma Modu**: yönetici canlı mutfağın değişmez görüntüsünde bir aksaklığı dener, normal ve aksaklık altındaki kuyrukları iki kurtarma stratejisiyle karşılaştırır, seçtiği senaryoyu ve planı açık onayla uygular. Karşılaştırma, hızlanan ve daha fazla bekleyen masaları gerekçeleriyle gösterir.

## Geliştirme durumu ve başlangıç rehberi

Proje henüz temel hazırlık aşamasındadır. Ortak veri modelleri, KitchenService sözleşmesi, paket iskeleti ve başlangıç testleri mevcuttur. Üye 3'ün ilk parçası olarak altı hazır senaryo, salt okunur etki analizi ve senaryoya özel müdahale yönlendirmeleri bağımsız konsol menüsünde çalışır; [senaryo rehberinde](docs/simulation/SCENARIOS.md) kapsam ve komutlar vardır. Main şu anda yalnızca proje başlığını yazdırır; tam sipariş, planlama ve onay akışları henüz uygulanmış değildir.

**Kodlamadan önce [proje geliştirme rehberini](docs/PROJECT_GUIDE.md) okuyun.** Bu belge ürün kapsamını, üç modülün sınırlarını, süre/fiyat/durum kurallarını, P0 ortak sözleşme revizyonunu, iki planlama algoritmasını, sayısal demo verisini ve kabul ölçütlerini belirler.

| Modül | Sorumluluk | Kalıplar |
|---|---|---|
| `com.restaurant.ordering` | Menü, eklentiler, sepet ve doğrulanmış sipariş | Decorator, Builder |
| `com.restaurant.kitchen` | Canlı istasyon kuyrukları, yaşam döngüsü, komutlar ve plan uygulama | State, Command |
| `com.restaurant.simulation` | Salt okunur prova, etki hesabı, alternatif planlar ve yönetici onayı | Strategy |
| `com.restaurant.common` | Paylaşılan sözleşmeler ve değişmez modeller | Ekipçe yönetilir |
| `com.restaurant.app` | Main, CLI bağlantıları ve demo yükleme/sıfırlama | Entegrasyon alanı |

İlk sürüm tek süreçte bellek içi veriyle çalışır. Ödeme, POS, veritabanı ve gerçek kimlik doğrulama kapsam dışıdır. Süreler örnek veriyle üretilen tahminlerdir.

## İlk kurulum

1. JDK 21 kurun; `java --version` ile kontrol edin.
2. Git kurun, GitHub collaborator davetini kabul edin.
3. Depoyu klonlayıp dev dalına geçin:

```bash
git clone https://github.com/Nedreksa/restaurant-ordering-kitchen-system.git
cd restaurant-ordering-kitchen-system
git switch dev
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

BUILD SUCCESS derleme/test sonucudur; tüm hedef özelliklerin tamamlandığını göstermez. Geliştirme sırasında geçen kabul senaryolarını PR'da belirtin.

## Dal ve paket kuralları

- `main` ve `dev` dallarına doğrudan push yapılmaz; değişiklikler PR ile gider. Özellik PR'larının hedefi `dev`dir.
- Modül dalları: `feature/uye1-ordering`, `feature/uye2-kitchen`, `feature/uye3-simulation`; kısa iş dalları bu alan adlarını temel alabilir.
- Herkes kendi modül paketinde ve ilgili testlerinde çalışır. Başka modülün somut sınıfına bağımlılık kurulmaz.
- `common`, `app` ve ortak doküman değişiklikleri aynı anda çakışacak biçimde yapılmaz; ekip koordinasyonuyla ayrı PR açılır. Common sözleşmesi ekipçe değerlendirilmeden değiştirilmez.
- Planlama ve canlı plan uygulamasına başlamadan rehberdeki P0 ortak model revizyonu tamamlanır. Mevcut DTO'larla yapılabilen senaryo/etki analizi gibi bağımsız ilk parçalar, P0 alanları varmış gibi davranmadan ilerleyebilir. Test fixture/stub'larıyla modüller paralel çalışır.

Yeni özellik dalı:

```bash
git switch dev
git pull --ff-only origin dev
git switch -c feature/uyeX-modul
```

Her oturumda kendi özellik dalınızdayken güncel dev değişikliklerini alın:

```bash
git fetch origin
git merge origin/dev
```

Küçük değişikliklerle ilerleyin, ilgili testleri çalıştırın ve PR açıklamasında sonuçları yazın. Commit örnekleri: `feat(ordering): ...`, `test(kitchen): ...`, `fix(simulation): ...`, `docs: ...`. PR şablonundaki kabul ölçütlerini ve common değişikliği kontrolünü doldurun.

## Demo ve teslim hedefi

Hedef demo; özelleştirilmiş sipariş, istasyon yönlendirmesi, geçerli/geçersiz durum geçişi, fritöz kesintisi provası, dört plan karşılaştırması, iptal, onay ve eski planın reddini kapsar. Tekrarlanabilir veri ve beklenen sayılar [rehberde](docs/PROJECT_GUIDE.md) bulunur.

Son teslim 10 Aralık 2026; ekip içi son kontrol 9 Aralık. Tasarım raporu, beş kalıp eşleme/trade-off açıklaması, genel sınıf diyagramı, kalıp başına sequence diagram, AI kullanım beyanı ve tüm üyelerin konuştuğu en çok 10 dakikalık İngilizce liste dışı YouTube videosu hazırlanacaktır. Henüz tamamlanmayan teslimler rehberde işaretlenmemiş kontrol listesi olarak tutulur.
