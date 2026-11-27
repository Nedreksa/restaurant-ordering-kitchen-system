package com.restaurant.simulation.scenario;

import com.restaurant.common.DisruptionScenario;
import com.restaurant.common.StationType;

import java.util.List;
import java.util.Objects;

/** Creates scenarios accepted by the simulation module without changing shared DTOs. */
public final class ScenarioCatalog {
    private ScenarioCatalog() {
    }

    /** Returns immutable demo presets; durations and multipliers are example data. */
    public static List<DisruptionScenario> presets() {
        return examples().stream().map(ScenarioExample::scenario).toList();
    }

    /**
     * Presentation scenarios covering all five stations and three mechanisms:
     * outage, slowdown, and an outage followed by slower preparation.
     * Response guidance is advisory; it does not execute kitchen operations.
     */
    public static List<ScenarioExample> examples() {
        return List.of(
                new ScenarioExample(
                        create("FRYER-OUTAGE-5", "Fritöz 5 dakika devre dışı", StationType.FRYER,
                                5, 1.0, "Fritözdeki bitmemiş işler kesinti adayıdır."),
                        "Fritöz arızası patates ve kızartma hazırlığını durduruyor.",
                        "Kesinti anında başlar; hazırlık 5 dakika sonra aynı hızla devam eder.",
                        "Kesintiyi mutfak sorumlusuyla doğrula; fritözde yeni iş başlatmayı beklet, aktif işlerin kalan süresini koru.",
                        "Kızartma ile aynı masaya gidecek ana yemekleri birlikte değerlendir; masa senkronizasyonunu karşılaştır.",
                        "Kısa işleri öne almak ortalamayı düşürebilir; uzun siparişleri daha fazla bekletebilir."),
                new ScenarioExample(
                        create("GRILL-SLOWDOWN", "Izgara ekibinde personel eksikliği", StationType.GRILL,
                                0, 1.5, "Mevcut ızgara işlerinin kalan hazırlık süresi yüzde 50 artar."),
                        "Izgara ekibinin azalması hazırlığı yavaşlatıyor.",
                        "Personel sayısı modellenmez; mevcut işlerin kalan süresine 1.5 çarpanı uygulanacağı varsayılır.",
                        "Ekip dağılımını ve yeni hazırlık hızını doğrula; eski tahminleri geçerli servis sözü olarak kullanma.",
                        "Kısa iş önceliği ile aynı masanın ürünlerini yakın bitirme hedefini karşılaştır.",
                        "Kısa siparişleri hızlandırmak uzun hazırlıkları geriye itebilir; personel görevlendirmesi bu sistemde otomatik yapılmaz."),
                new ScenarioExample(
                        create("OVEN-OUTAGE-8", "Fırın 8 dakika devre dışı", StationType.OVEN,
                                8, 1.0, "Fırın ürünleri geçici kesinti adayıdır."),
                        "Fırın arızası fırında hazırlanacak ürünleri bekletiyor.",
                        "Örnek kesinti 8 dakikadır; tüm fırın işleri kendi istasyonunda kalır.",
                        "Fırın sorumlusundan dönüş süresini doğrula; fırın işlerini ızgaraya veya fritöze otomatik taşıma.",
                        "Fırın ürününü bekleyen masaların diğer yemeklerini birlikte değerlendir.",
                        "Kuyruk sırası değişebilir fakat bu planlama mevcut ekipman kapasitesini artırmaz."),
                new ScenarioExample(
                        create("COLD-PREP-PAUSE-4", "Soğuk hazırlık alanı 4 dakika kullanılamıyor", StationType.COLD_PREP,
                                4, 1.0, "Hazırlık alanının geçici kapanması yeni işleri bekletir."),
                        "Çalışma alanının geçici kullanılamaması salata ve soğuk ürünleri bekletiyor.",
                        "Alan 4 dakika sonra açılır; kalıcı malzeme tükenmesi veya stok hesabı modellenmez.",
                        "Alanı yeniden kullanılabilir hale getirecek sorumludan süre al; bu istasyonda yeni hazırlığı beklet.",
                        "Soğuk ürünün gecikmesiyle aynı masadaki sıcak ürünlerin hazır olma farkını değerlendirmeyi hedefle.",
                        "Diğer istasyonları gereksiz yere yavaşlatmak başka masaları bekletebilir; etkilenen masaları ayrı göster."),
                new ScenarioExample(
                        create("BEVERAGE-SLOWDOWN", "İçecek makinesi yavaş çalışıyor", StationType.BEVERAGE,
                                0, 2.0, "Mevcut içecek işlerinin kalan hazırlık süresi iki katına çıkar."),
                        "İçecek ekipmanındaki yavaşlama içecek kuyruğunu uzatıyor.",
                        "Makine kapanmaz; mevcut içecek işlerinin kalan süresi için 2.0 çarpanı varsayılır.",
                        "Makinenin çalıştığını ve yavaşlama oranını doğrula; içecek bekleyen masaları servis sorumlusuna bildir.",
                        "İçecek kuyruğunda kısa işler ve masa bütünlüğü hedefleriyle alternatif sıraları değerlendirmeyi hedefle.",
                        "Yalnızca içecek hızına odaklanmak aynı masanın yemekleriyle zaman farkını büyütebilir."),
                new ScenarioExample(
                        create("FRYER-RECOVERY", "Fritöz açılıyor ama eski hızına dönemiyor", StationType.FRYER,
                                3, 1.5, "Önce 3 dakika kesinti, ardından mevcut işlerde yüzde 50 süre artışı."),
                        "Fritöz arıza sonrası açılıyor fakat hazırlık hâlâ yavaş sürüyor.",
                        "Önce 3 dakikalık kesinti, ardından kalan hazırlık sürelerine bir kez 1.5 çarpanı uygulanacağı varsayılır.",
                        "Yeniden açılmayı doğrula; ekipmanın eski hızına döndüğünü varsaymadan yeni durumu değerlendir.",
                        "Hem kapanma süresini hem yavaş toparlanmayı içeren durumu iki planlama hedefiyle karşılaştırmayı hedefle.",
                        "Yalnızca arıza süresini dikkate almak toparlanmayı olduğundan hızlı gösterebilir.")
        );
    }

    /** Creates a custom outage, slowdown, combined or no-op scenario. */
    public static DisruptionScenario create(String id, String name, StationType station,
                                            int outageMinutes, double loadMultiplier, String description) {
        DisruptionScenario scenario = new DisruptionScenario(
                id == null ? null : id.trim(), name == null ? null : name.trim(),
                station, outageMinutes, loadMultiplier, description);
        validate(scenario);
        return scenario;
    }

    /**
     * Explicit simulation entry check. Shared scenarios also enforce finite,
     * non-speed-up multipliers; null is rejected before any forecast is started.
     */
    public static void validate(DisruptionScenario scenario) {
        Objects.requireNonNull(scenario, "scenario null olamaz.");
        if (!Double.isFinite(scenario.loadMultiplier()) || scenario.loadMultiplier() < 1.0) {
            throw new IllegalArgumentException("Yoğunluk çarpanı sonlu ve en az 1 olmalıdır.");
        }
    }
}
