# Canlı çalışma ajandası

Son güncelleme: 2 Ocak 2027

| | |
|---|---|
| Uygulama | Phone Cleaner AI Robot, `com.bangiapps.aicleaner` |
| Sürüm | 1.0.0 (1), hiç yayınlanmadı |
| Dal / PR | `claude/broomy-ai`, taslak PR #33 (birleştirilmedi) |
| Hedef | Sahibin kendi Play hesabında ilk yayın |

İlgili belgeler: [yayın listesi](PLAY_RELEASE_CHECKLIST.md) · [veri güvenliği](docs/release-1.0/DATA_SAFETY.md) · [izinler](docs/PERMISSIONS.md) · [reklam yerleri](docs/AD_PLACEMENTS.md) · [rakipler](BENCHMARK_RESEARCH.md) · [lisanslar](ASSET_SOURCES.md) · [ölçümler](QA_METRICS.md)

## Kesinleşmiş kararlar
- 17 Aralık 2026 (sahip): kendi hesabından yeni uygulama; adda "AI"; abonelik yok; Pro kapıları ödüllü reklam kapısı; yeni AdMob, site, paket ve imza anahtarı.
- 31 Aralık 2026 (sahip): iş bu depoda sürer, yeni imza anahtarı.
- 1 Ocak 2027 (sahip): "Broomy AI" adı geri alındı; ad aranan kelimelerle başlar ve AI ile biter (tercih: Smart Cleaner AI). AI süs değil, uygulamanın baş oyuncusu olacak. Ödüllü reklam gelirin öznesi, geçiş reklamı kalır, isteyen reklamsız sürüme geçebilir. Ad, AI özellikleri ve reklamsız model için önce ChatGPT, DeepSeek ve Gemini'ye sorulur.
- 2 Ocak 2027 (sahip): ad "Phone Cleaner AI Robot", robot, yeni renkler ve kodlama onaylandı. Mağaza yayını ve birleştirme onayı ayrıca alınacak.
- 2 Ocak 2027 (sahip): reklam düzeni kısılmaz. Açılış reklamı günde en çok 4, geçiş günde 4 ve 3 dk ara, ödüllü video sınırsız.
- 2 Ocak 2027 (sahip): "Robot sorar, sen karar verirsin" tasarımı, animasyonlar ve yeni Araçlar sayfası onaylandı. Uygulama akışı: tek ekranda tek soru; "Evet" onaydır (dosyaların hepsi Çöp’e gidebiliyorsa), değilse ayrıntılı onay sayfası önce gelir.
- 2 Ocak 2027 (sahip): test APK’sına Test Lab eklendi (dokunuş, tepki, akıcılık, donma, çökme, işaretlenen ekran). Yalnız `debug` ve `qa`; Play sürümüne girmez.
- 2 Ocak 2027 (sahip, ilk telefon raporu): açılan her dosya kendi sayfasından tek dokunuşla Çöp’e atılabilir (7 gün, "Geri al"); Çöp’te tutulmayan türlerde önce kalıcı silme sayfası sorar. Robotun seçtikleri ana ekranda sorunun üstünde açılır, "İptal" soruya döner. İç sayfalarda robot ve hareket.
- 1 Ocak 2027 (sahip): kişisel ad hiçbir yerde geçmez, yalnız "Bangi Apps".
- Temizlik hiçbir zaman reklama bağlı değildir.
- Ön seçili hiçbir dosya geri dönüşsüz silinmez (tek istisna: galerinin yeniden ürettiği önizlemeler).

## Onay bekleyenler
1. Play Console'da `ad_free_forever` ürünü (tek seferlik, önerilen fiyat 7,99 USD) ve ad için EUIPO, WIPO, TÜRKPATENT taraması: DOĞRULANMALI.
3. Mağaza metninin girişi ve afiş başlığı (aşağıda P0-2).

## P0: yayın, güvenlik, politika

| No | İş | Durum | Kabul ölçütü | Dosya / sistem | Risk |
|---|---|---|---|---|---|
| P0-1 | AdMob uygulama kimliği, 5 birim, izin mesajı | Sahipten bekleniyor | `validateRelease` geçer | `app/admob.properties` | Boşken yayın paketi üretilmez |
| P0-2 | "Tüm dosyalara erişim" beyanı ve onu destekleyen mağaza metni | Öneri hazır, onay bekliyor | Tanıtımın ilk cümlesi dosya/depolama yönetimini söyler; beyan videosu hazır | `store-assets/listing-*`, afiş | Red. Google "dosya yönetimi"ni sayıyor, temizleyiciyi adıyla saymıyor, "medya erişimi"ni geçersiz sayıyor. Metin ve afiş şu an fotoğrafla açılıyor |
| P0-3 | Destek e-postası ve site adresi | Sahipten bekleniyor | `{{SUPPORT_EMAIL}}` hiçbir dosyada kalmaz, site açılır | `docs/site/*.html`, politikalar | Beyan formu gönderilemez |
| P0-4 | Yeni imza anahtarı | Üretildi, sahibine verildi; yayın iş akışına bağlanacak | `RELEASE_BINARY_GATE_PASS` | CI sırları | Anahtar kaybı |
| P0-5 | Gerçek telefon testi | Yapılmadı | `QA_METRICS.md` içindeki açık liste kapanır | Telefon | Reklam, izin formu ve modeller yalnız emülatörde görüldü |
| P0-6 | İkonun kökeni | Tamam: robot bu proje için koddan çizildi | `ASSET_SOURCES.md` satırı KANITLI | `store-assets/render_art.py` | yok |
| P0-7 | Belge kalkanının gerçek fişlerle denenmesi | Yapılmadı | Sahibin fiş, dekont ve kimlik görüntüleri korunur | telefon | Kaçan belge uygulamanın ana vaadini bozar |
| P0-8 | Satın almanın Play test hesabıyla denenmesi | Yapılmadı | Satın alma, iade ve geri yükleme görüldü | Play Console | Ürün açılmadan denenemez |

## P1: güven ve gelir

| No | İş | Durum | Kabul ölçütü | Dosya / sistem | Risk |
|---|---|---|---|---|---|
| P1-1 | Yeni mağaza ekran görüntüleri (10 dil) | Yapılacak | Gerçek ekranlar, ödeme karesi yok | `store-assets/` | Eski görseller eski uygulamaya ait |
| P1-2 | "Önerim" içindeki eski belgeler | Tamam: okunmamış ya da belgeye benzeyen dosya önerilmez | `DocumentRulesTest`, emülatör testi | `shield/` | Kaçan belge |
| P1-3 | 30.000 fotoğraflı gerçek telefonda süre ve ısı | Yapılmadı | Süre `QA_METRICS.md`'de | `SimilarFinder.kt` | Uzun tarama |
| P1-4 | ru, ar, id metinlerini ana dili olan biri okur | Yapılmadı | Düzeltmeler işlenir | `values-*` | Çeviri kokusu |

## P2
- Benzerlik hassasiyeti ayarı (rakip yorumlarında isteniyor, DOĞRULANMALI).
- Uygulama kaldırılınca `.CleanerRobotTrash` telefonda kalır; politikada yazıyor, uygulama içinde de söylenebilir.
- dHash zaman penceresi 512 kare: aynı sahnenin çok uzak zamanlı çekimleri ancak neredeyse aynıysa eşleşir. Bilinen sınır.

## Tamamlananlar
- 2 Oca 2027: yeni ad (10 dil), palet, robot, ikon; belge kalkanı; Temizle / İncele / Sakla planı ve nedenler; ana ekranda hedef; aynı videoyu karelerinden bulma; hep saklanan türü önermeme; tek seferlik reklam kaldırma.
- 31 Ara 2026, red team: benzer fotoğrafta kalacak kare taşımadan hemen önce denetleniyor; küçük video kopyası, orijinal yoksa asla silinmiyor; orijinal, kopya yoksa Çöp'e gitmiyor; telefon saati sıçrarsa Çöp boşalmıyor; geçici dosyalar artık Çöp'e gidiyor; açık kaynak lisans sayfası; hacim sorgusu dosya başına değil bir kez; Fransızca `Mo`, Rusça `МБ`.
- 22 Ara 2026: yeni kimlik, abonelik yerine ödüllü videolar, AdMob ve izin formu, 16 KB denetimi, mağaza metinleri.

## Sonraki oturumun ilk 3 adımı
1. Sahibin telefon testindeki bulguları düzelt (önce belge kalkanı).
2. AdMob kimlikleri, e-posta ve site adresini işle; yayın paketini (`release-aab.yml`) çalıştır.
3. Onaylanan mağaza girişini 10 dile işle, ekran görüntülerini üret.
