# Üye 3 — U3-10: Prova ve açık onay akışını birleştirme

## Amaç

Senaryo karşılaştırması ile yönetici plan onayı ayrı bileşenlerdi; uygulama katmanı bunları tek bir yönetici oturumunda sıralı biçimde kullanamıyordu. Bu görev, salt okunur prova çıktısını aynı karşılaştırma sonucunu kullanan isteğe bağlı plan seçimi ve açık onay adımına bağlar.

## Akış

1. Yönetici senaryo seçer; `SimulationCliHandler` canlı durumun tek snapshot'ını alır ve dört yönlü karşılaştırmayı gösterir.
2. Doğrudan etkilenecek hazırlık işi yoksa sistem plan uygulama seçeneği sunmaz ve canlı mutfağın değişmediğini belirtir.
3. Etki varsa yönetici ayrıca plan-onay adımına geçmeyi seçebilir. Hayır veya EOF canlı servise yazmaz.
4. Onay adımında yalnızca aynı karşılaştırmada üretilen strateji planları listelenir. Yönetici planı seçer ve son soruda ayrıca onaylarsa `RecoveryPlanApprovalCliHandler` üzerinden `RecoveryPlanApprovalService` çağrılır.
5. Başarılı uygulama, stale revision veya servis reddi sonrasında oturum yeni prova için menüye döner.

## Sınırlar ve hata korumaları

- `SimulationCliHandler.runOneScenario` tek bir salt okunur `PlanComparisonResult` döndürür; `KitchenService` yazma API'si almaz ve çağırmaz.
- Yeni `SimulationWorkflowCliHandler` iki hazır handler'ı birleştirir; kendisi snapshot değiştirmez veya RecoveryPlan göndermez.
- Plan yazma kapısı yalnızca `RecoveryPlanApprovalCliHandler` içindeki plan seçimi ve son E/H onayıyla açılır.
- 0, H, EOF veya geçersiz senaryo girdisi canlı mutfağı değiştirmez. Geçersiz girdiler tekrar sorulur.
- Etkisiz senaryo, boş veya sadece hazır işler için gereksiz bir uygulama adımı gösterilmez.
- Gerçek mutfak uygulaması hâlâ çağrı sınırında revision, tam görev kümesi ve atomiklik doğrulamasından sorumludur. Concrete `KitchenService` hazır olmadan bu handler `Main`'e bağlanmaz.

## Kabul ölçütleri

- Tek yönetici oturumu senaryo seçimi, karşılaştırma, isteğe bağlı plan seçimi ve son onay aşamalarını sıralar.
- Onay aşamasına verilen `PlanComparisonResult`, ekrandaki aynı snapshot revision ve senaryosunu taşır; yeniden hesaplanmaz.
- Prova ve plan sunumu hata verirse oturum kapanmadan yeni senaryoya dönülebilir.
- Hayır/vazgeçme/EOF durumlarında onay servisi çağrılmaz.
- Eski revision veya mutfak servis reddi başarısız uygulama olarak gösterilir; oturum yeni prova için kullanılabilir.
- Salt okunur demo handler'ının `run` davranışı ve yazma API'sinden bağımsızlığı korunur.

## Mevcut entegrasyon sınırı

Yönetici iş akışı `Main` içindeki uygulama menüsüne bağlanmıştır. Main; OrderingService, KitchenCliHandler ve RecoveryPlanApprovalService için aynı gerçek `KitchenFacade` örneğini kullanır, tek Scanner'ı tüm ekranlara verir ve onaysız plan için mutfağa yazma çağrısı yapmaz. Entegre uygulama menüsünde test stub'ı ve geliştirme amaçlı sahte plan komutu kullanılmaz. Adım adım ürün demosu [uçtan uca demo rehberindedir](../INTEGRATION_DEMO.md).
