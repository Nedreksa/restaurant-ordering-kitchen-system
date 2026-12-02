# Üye 3 — U3-06: Dört yönlü prova karşılaştırma CLI'ı

## Amaç

Mevcut senaryo menüsünü sunumda kullanılabilir bir karşılaştırma akışına genişlet. Yönetici altı hazır aksaklık senaryosundan birini seçer; sistem aynı değişmez mutfak görüntüsü üzerinde normal FIFO'yu, aksaklıkta FIFO'yu ve kayıtlı kurtarma stratejilerini gösterir.

Bu görev yalnızca prova ve açıklamadır. Canlı mutfak snapshot sağlayıcısından okunur; kuyruk değiştirmez, plan onaylamaz ve `KitchenService.applyRecoveryPlan` çağırmaz.

## Kullanıcıya gösterilen bilgi

- Senaryo adı, sorun, varsayım, hedef istasyon ve kaynak snapshot revision'ı.
- Doğrudan etki adayları, aynı masa/siparişle ilişkili işler ve etkilenmeyen işler.
- Normal FIFO ile aksaklıkta FIFO için sipariş başına kalan tamamlanma ve ek gecikme.
- Her kurtarma stratejisi için aksaklıkta FIFO'ya göre ortalama bekleme, en büyük masa farkı, son bitiş ve sipariş/masa bekleme değişimleri.
- Her planın açıklama gerekçesi ve istasyon kuyruğundaki eski/yeni görev sırası.
- Negatif fark ilgili metriğin düşmesi, pozitif fark yükselmesi demektir. Ortalama bekleme ile masa senkronizasyonu ayrı hedeflerdir; sistem tek kazanan seçmez.

## Teknik yapı

- `SimulationCliHandler` snapshot sağlayıcısını ve `RecoverySimulationEngine`'i constructor ile alır.
- Basit demo constructor'ı `TableSyncRecoveryStrategy` ve `LoadBalancingRecoveryStrategy`'yi kaydeder; uygulama farklı strateji listesi veya motor verebilir.
- Bir senaryo seçildiğinde snapshot bir kez alınır. FIFO ve strateji tahminleri motorun aynı `PlanComparisonResult` çıktısından yazdırılır.
- Menü sayı olmayan, aralık dışı, `0` ve EOF girişlerinde güvenli biçimde devam eder veya çıkar.
- Konsol formatlaması sonucu hesaplamaz; süre ve farklar karşılaştırma modelinden gelir.
- `ScenarioPresentationDemo` mevcut beş istasyonlu fixture ile bu menüyü bağımsız çalıştırır.

## Bitti ölçütleri

1. Her senaryo seçimi aynı snapshot revision'ına bağlı normal FIFO, aksaklıkta FIFO ve bütün kayıtlı strateji planlarını üretir.
2. Etki raporu ve FIFO değerleri ayrıca yeniden hesaplanmaz; motorun tek karşılaştırma çıktısı kullanılır.
3. Sipariş ve masa değişimleri aksaklıkta FIFO'ya göre ve açık işaretlerle gösterilir.
4. Öneri gerekçesi ve kuyruk sırası sunulur; plan onaysız kalır.
5. Salt okunur güvence: handler `KitchenService` değil yalnızca `Supplier<KitchenSnapshot>` alır; uygulama metodu veya mutfak yazma API'si çağrılamaz.
6. Geçersiz strategy planı veya tahmin taşması CLI'ı kapatmadan prova hatası olarak gösterilir.
7. `ScenarioPresentationDemo` üzerinden beş istasyonlu demo çalıştırılabilir.

## Hata önleme ve sınırlar

- FIFO ile strategy kazanımını karıştırma: strategy farkları yalnızca aksaklıkta FIFO'ya göre sunulur; normal FIFO aksaklığın ek etkisini açıklar.
- Siparişleri tek metriğe göre sıralayıp evrensel kazanan ilan etme: ortalama ve masa farkı ayrı gösterilir.
- Canlı duruma prova sonucu yazma: bu işte mutfak yazma servisi bağımlılığı yoktur.
- Model sürelerini CLI'da yeniden hesaplama: görev sırası ve tüm metrikler `RecoverySimulationEngine` sonucundan okunur.
- Yönetici onayı ve atomik canlı uygulama başka entegrasyon görevidir. Somut `KitchenService` uygulaması, revision'ı uygulama sınırında tekrar denetlemeli, tam planı atomik kaydetmeli ve tekrar uygulamayı idempotent biçimde reddetmelidir.

## Dal bağımlılığı

Bu görev `RecoverySimulationEngine`'i ekleyen U3-05 PR'ına dayanır. Bu nedenle çalışma dalı o özellik dalından türetilir; U3-05 `dev`'e girdikten sonra bu PR'ın tabanı `dev` olarak güncellenmelidir. `main` veya `dev` üzerinde doğrudan geliştirme yapılmaz.
