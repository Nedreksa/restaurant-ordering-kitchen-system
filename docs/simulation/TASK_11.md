# Üye 3 — U3-07: Yönetici plan onayı ve canlı mutfağa uygulama kapısı

## Amaç

U3-06'nın salt okunur prova karşılaştırmasının ardından yönetici, karşılaştırmada üretilmiş planlardan birini seçip açıkça onaylayabilmelidir. Bu görev kullanıcı niyetini görünür kılar ve sadece onaylı immutable kopyayı `KitchenService` sınırına gönderir.

Bu modül mutfağın concrete uygulamasını veya atomik commit mantığını sahiplenmez. `KitchenService.applyRecoveryPlan` uygulaması; revision, tam görev kümesi, istasyon, sıra, kapasite, idempotency ve senaryo değerlerini tekrar doğrulamalı, tüm değişiklikleri ya birlikte yazmalı ya da hiç yazmamalıdır.

## Yeni bileşenler

- `RecoveryPlanApprovalCliHandler`: tek `PlanComparisonResult` içindeki strateji planlarını metrikleri ve gerekçeleriyle gösterir; kullanıcıdan listedeki bir planı seçmesini ve son kez açıkça onaylamasını ister.
- `RecoveryPlanApprovalService`: öneri planının hâlâ geçerli revision'dan geldiğini kontrol eder, `approve()` ile yeni bir plan kopyası üretir ve yalnızca bu kopyayı `KitchenService.applyRecoveryPlan` metoduna yollar.

## Akış ve kurallar

1. Seçenekler yalnızca karşılaştırma motorunun ürettiği Strategy sonuçlarından alınır; CLI serbest plan kimliği veya kullanıcıdan görev/sıra kabul etmez.
2. Metrikler aksaklıkta FIFO'ya göre gösterilir. Hız, masa senkronizasyonu ve son bitiş ödünleşimleri ayrı kalır; sistem otomatik kazanan ilan etmez.
3. `0`, hayır, EOF veya hatalı/onaysız bırakılan seçim canlı mutfağa hiç yazmaz.
4. Evet onayından sonra servis snapshot'ı tekrar alınır. Revision `sourceRevision` ile uyuşmuyorsa `STALE_PLAN` olarak uygulanma kesilir ve yeni prova istenir.
5. Revision uygunsa `approved=false` öneriden `approved=true` immutable kopya üretilir. Orijinal karşılaştırma sonucu değişmez.
6. Onaylı kopya `KitchenService.applyRecoveryPlan` çağrısına tam bir kez gönderilir. Bu çağrı hata verirse CLI hatayı gösterir ve devam edebilir.
7. Revision'ın ön kontrolü tek başına eşzamanlılık koruması değildir. Gerçek mutfak servisi çağrı sınırında revision'ı tekrar doğrulayıp senaryo ve kuyruğu atomik uygulamalıdır.
8. Bu handler ayrı kalır; U3-06'nın salt okunur `SimulationCliHandler`'ı `KitchenService` yazma bağımlılığı almaz. `Main` ile birleştirme, diğer üyelerin modülleri bağlanınca entegrasyon işidir.

## Hata ve sınır yönetimi

- Boş/null servis, girdi, çıktı veya karşılaştırma başta reddedilir.
- Sayı olmayan ve aralık dışı seçimler tekrar sorulur; EOF güvenli vazgeçme sayılır.
- Son onay E/H, evet/hayır ve y/n biçimlerini kabul eder; belirsiz giriş yeniden sorulur.
- Önceden onaylanmış plan tekrar öneri olarak kullanılamaz.
- Servis hatası terminal akışını kapatmaz. Mesajı olmayan beklenmedik çalışma zamanı hatasında exception türü gösterilir.
- Uygulama öncesi revision kontrolü ile atomik mutasyon arasında bir eşzamanlı değişiklik olabilir; güvenlik garantisi mutfağın `applyRecoveryPlan` uygulamasındadır.

## Bitti ölçütleri

- Karşılaştırmadaki stratejiler, metrikler, gerekçeler ve plan kimlikleri seçim ekranında görünür.
- Yalnızca listelenmiş Strategy planı seçilebilir.
- Vazgeçme, hayır ve EOF durumlarında `applyRecoveryPlan` çağrısı yapılmaz.
- Evet durumunda yalnızca `approved=true` kopya, kaynak revision eşleşiyorsa servise gönderilir.
- Eski revision servis yazma çağrısından önce reddedilir; yarış durumlarında son doğrulamayı ve atomik kaydı mutfak servisi yapar.
- Salt okunur prova handler'ı ve motor davranışı değişmez kalır.

## Dal ve entegrasyon

Bu özellik ayrı `feature/uye3-07-plan-approval-flow` dalında geliştirilir; PR hedefi `dev` olur. Canlı entegrasyon, `KitchenService` concrete implementation'ı hazır olduktan sonra `Main` içinde bağlanır. `main`/`dev` üzerinde doğrudan geliştirme yapılmaz.
