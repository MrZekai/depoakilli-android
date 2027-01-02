# Kaynak, SDK, lisans sicili

2 Ocak 2027. Uygulama içi bildirim: Ayarlar > Gizlilik ve şartlar > Açık kaynak lisansları (`app/src/main/assets/licenses.txt`). İzinler: [docs/PERMISSIONS.md](docs/PERMISSIONS.md).

## Kütüphaneler

| Öğe | Lisans | Ticari kullanım | 16 KB / izin | Kanıt |
|---|---|---|---|---|
| AndroidX, Compose, WorkManager 2.10.1, Media3 1.10.1, Material Icons | Apache 2.0 | Serbest, bildirimle | graphics-path `.so` 16 KB uyumlu | KANITLI (Google Maven POM) |
| Kotlin 2.2.21, coroutines 1.10.2 | Apache 2.0 | Serbest, bildirimle | yok | KANITLI (resmî depo, sürüm etiketi) |
| MediaPipe tasks-vision 0.10.35 | Apache 2.0 + ek bildirim | Serbest, bildirimle | `.so` 16 KB uyumlu | KANITLI (POM, resmî depo) |
| Guava, Flogger, Data Transport | Apache 2.0 | Serbest, bildirimle | Veri gönderimi manifestte kapalı | KANITLI (resmî depo / POM) |
| Protocol Buffers | BSD 3-Clause | Serbest, bildirimle | yok | KANITLI (resmî depo) |
| Google Mobile Ads 25.4.0, UMP 4.0.0 | Android SDK License | Google şartlarıyla | INTERNET, AD_ID, reklam hizmetleri | KANITLI (POM); şart metni okunmadı |
| Play In-App Review 2.0.2 | Play Core SDK şartları | Google şartlarıyla | yok | KANITLI (POM); şart metni okunmadı |
| ML Kit metin okuma 16.0.1 (model uygulamanın içinde) | ML Kit şartları | Google şartlarıyla | `.so` hizası CI'da denetleniyor | Şart metni okunmadı |
| Play Billing 9.1.0 | Android SDK License | Google şartlarıyla | BILLING izni | Şart metni okunmadı |
| ML Kit yüz 17.1.0, etiket 16.0.8 | ML Kit şartları | Google şartlarıyla | Model Play hizmetlerinden iner | KANITLI (POM); şart metni okunmadı |

Dolaylı bağımlılıkların tam ağacı çıkarılmadı: DOĞRULANMALI.

## Model, yazı tipi, görsel, metin

| Öğe | Köken | Lisans | Kanıt |
|---|---|---|---|
| 3B robot filmleri, kova, dosya simgeleri (`res/raw/robot_*.webp`, `drawable-nodpi/`) | Kendi modelimiz, Blender ile kodla çizildi (`scripts/art/`) | Bize ait; hazır model, doku veya yapay zekâ görseli yok | Kaynak kod depoda |
| `assets/models/similar_embedder.tflite` | MediaPipe MobileNet V3 small | Apache 2.0 | KANITLI (dosyanın kendi bilgisi, sabit SHA-256). İndirme adresi kayıtlı değil: DOĞRULANMALI |
| `res/font/archivo_variable.ttf` | Omnibus-Type Archivo | SIL OFL 1.1 | KANITLI (`docs/ARCHIVO_FONT_LICENSE.txt`) |
| Robot, ikon, bildirim simgesi, `icon-512.png`, afiş | Bu proje için koddan çizildi (`store-assets/render_art.py`, `ui/robot/Robot.kt`), dış görsel yok | Projenin kendisi | KANITLI |
| Mağaza ve uygulama çevirileri | Bu proje için yazıldı; 8 dil Claude ile çevrildi | Projenin kendisi | KANITLI (22 Ara 2026 çalışma kaydı); eski metinlerin çevirmeni kayıtlı değil |
| Gizlilik ve şartlar | Bu proje için yazıldı | Projenin kendisi | Hukukçu incelemedi |
| Ekran görüntüsü, tanıtım videosu | Henüz yok | | Eklenince içindeki fotoğraflar buraya yazılır |

Test dosyaları CI'da üretilir, uygulamaya girmez.
