# Canlı çalışma ajandası

Son güncelleme: 31 Aralık 2026

| | |
|---|---|
| Uygulama | Broomy AI, `com.bangiapps.aicleaner` |
| Sürüm | 1.0.0 (1), hiç yayınlanmadı |
| Dal / PR | `claude/broomy-ai`, taslak PR #33 (birleştirilmedi) |
| Hedef | Sahibin kendi Play hesabında ilk yayın |

İlgili belgeler: [yayın listesi](PLAY_RELEASE_CHECKLIST.md) · [veri güvenliği](docs/release-1.0/DATA_SAFETY.md) · [izinler](docs/PERMISSIONS.md) · [reklam yerleri](docs/AD_PLACEMENTS.md) · [rakipler](BENCHMARK_RESEARCH.md) · [lisanslar](ASSET_SOURCES.md) · [ölçümler](QA_METRICS.md)

## Kesinleşmiş kararlar
- 17 Aralık 2026 (sahip): kendi hesabından yeni uygulama; adda "AI"; abonelik yok; Pro kapıları ödüllü reklam kapısı; yeni AdMob, site, paket ve imza anahtarı.
- 31 Aralık 2026 (sahip): iş bu depoda sürer, yeni imza anahtarı.
- 1 Ocak 2027 (sahip): "Broomy AI" adı geri alındı; ad aranan kelimelerle başlar ve AI ile biter (tercih: Smart Cleaner AI). AI süs değil, uygulamanın baş oyuncusu olacak. Ödüllü reklam gelirin öznesi, geçiş reklamı kalır, isteyen reklamsız sürüme geçebilir. Ad, AI özellikleri ve reklamsız model için önce ChatGPT, DeepSeek ve Gemini'ye sorulur.
- 1 Ocak 2027 (sahip): kişisel ad hiçbir yerde geçmez, yalnız "Bangi Apps".
- Temizlik hiçbir zaman reklama bağlı değildir.
- Ön seçili hiçbir dosya geri dönüşsüz silinmez (tek istisna: galerinin yeniden ürettiği önizlemeler).

## Onay bekleyenler
1. Yeni ad, AI özellikleri, reklamsız model (üç yapay zekânın cevabı bekleniyor). Mağazada birebir "Smart Cleaner AI" adlı uygulama var.
2. İkon: eski uygulamanınkiyle aynı görsel, yenisi çizilecek.
3. Mağaza metninin girişi ve afiş başlığı (aşağıda P0-2).

## P0: yayın, güvenlik, politika

| No | İş | Durum | Kabul ölçütü | Dosya / sistem | Risk |
|---|---|---|---|---|---|
| P0-1 | AdMob uygulama kimliği, 5 birim, izin mesajı | Sahipten bekleniyor | `validateRelease` geçer | `app/admob.properties` | Boşken yayın paketi üretilmez |
| P0-2 | "Tüm dosyalara erişim" beyanı ve onu destekleyen mağaza metni | Öneri hazır, onay bekliyor | Tanıtımın ilk cümlesi dosya/depolama yönetimini söyler; beyan videosu hazır | `store-assets/listing-*`, afiş | Red. Google "dosya yönetimi"ni sayıyor, temizleyiciyi adıyla saymıyor, "medya erişimi"ni geçersiz sayıyor. Metin ve afiş şu an fotoğrafla açılıyor |
| P0-3 | Destek e-postası ve site adresi | Sahipten bekleniyor | `{{SUPPORT_EMAIL}}` hiçbir dosyada kalmaz, site açılır | `docs/site/*.html`, politikalar | Beyan formu gönderilemez |
| P0-4 | Yeni imza anahtarı | Üretildi, sahibine verildi; yayın iş akışına bağlanacak | `RELEASE_BINARY_GATE_PASS` | CI sırları | Anahtar kaybı |
| P0-5 | Gerçek telefon testi | Yapılmadı | `QA_METRICS.md` içindeki açık liste kapanır | Telefon | Reklam, izin formu ve modeller yalnız emülatörde görüldü |
| P0-6 | İkonun kökeni | Sahipten tek cümle bekleniyor | `ASSET_SOURCES.md` satırı KANITLI | ikon, afiş | Ticari kullanım hakkı yazılı değil |

## P1: güven ve gelir

| No | İş | Durum | Kabul ölçütü | Dosya / sistem | Risk |
|---|---|---|---|---|---|
| P1-1 | Yeni mağaza ekran görüntüleri (10 dil) | Yapılacak | Gerçek ekranlar, ödeme karesi yok | `store-assets/` | Eski görseller eski uygulamaya ait |
| P1-2 | "Önerim" içindeki 180 günden eski belgeler | Karar bekliyor | Belgeler tek tek sorulur ya da böyle kalır | `CleanModels.kt` `SUGGESTED` | Çöp'e gitse de "faturamı sildi" yorumu |
| P1-3 | 30.000 fotoğraflı gerçek telefonda süre ve ısı | Yapılmadı | Süre `QA_METRICS.md`'de | `SimilarFinder.kt` | Uzun tarama |
| P1-4 | ru, ar, id metinlerini ana dili olan biri okur | Yapılmadı | Düzeltmeler işlenir | `values-*` | Çeviri kokusu |

## P2
- Benzerlik hassasiyeti ayarı (rakip yorumlarında isteniyor, DOĞRULANMALI).
- Uygulama kaldırılınca `.BroomyTrash` telefonda kalır; politikada yazıyor, uygulama içinde de söylenebilir.
- dHash zaman penceresi 512 kare: aynı sahnenin çok uzak zamanlı çekimleri ancak neredeyse aynıysa eşleşir. Bilinen sınır.

## Tamamlananlar
- 31 Ara 2026, red team: benzer fotoğrafta kalacak kare taşımadan hemen önce denetleniyor; küçük video kopyası, orijinal yoksa asla silinmiyor; orijinal, kopya yoksa Çöp'e gitmiyor; telefon saati sıçrarsa Çöp boşalmıyor; geçici dosyalar artık Çöp'e gidiyor; açık kaynak lisans sayfası; hacim sorgusu dosya başına değil bir kez; Fransızca `Mo`, Rusça `МБ`.
- 22 Ara 2026: yeni kimlik, abonelik yerine ödüllü videolar, AdMob ve izin formu, 16 KB denetimi, mağaza metinleri.

## Sonraki oturumun ilk 3 adımı
1. Üç yapay zekânın cevabını puanla, adı ve AI özelliklerini kesinleştir, uygula.
2. AdMob kimlikleri, e-posta ve site adresini işle; yayın paketini (`release-aab.yml`) çalıştır.
3. Onaylanan mağaza girişini 10 dile işle, ekran görüntülerini üret.
