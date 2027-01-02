# Ölçüm ve test defteri

Ajanda: [PROJECT_AGENDA.md](PROJECT_AGENDA.md) · Elle test listesi: [docs/DEVICE_QA_CHECKLIST.md](docs/DEVICE_QA_CHECKLIST.md)

## Son ölçüm: 2 Ocak 2027, `1d81289` (Test Lab)

| Ölçüm | Sonuç |
|---|---|
| `full-checks`, `verify` | geçti |
| `device-qa` tam tur | 97 kontrol geçti; biri kaldı: test, Test Lab düğmesini yanlış adla aradı |
| `device-qa` kısa tur (`only=lab`, `a7954c5`) | hepsi geçti: düğme, panel, rapor, tepki süresi, işaretlenen ekranın resmi, dosya adı gizleme |
| Play sürümü | Test Lab yok (`src/nolab`), `validate-project.py` denetliyor |
| Gerçek telefon | doğrulanmadı |

## Önceki ölçüm: 2 Ocak 2027, `29988d1` (test-292)

| Ölçüm | Sonuç |
|---|---|
| `full-checks`, `verify` | geçti |
| `device-qa` (API 34 emülatör) | 96/97. Kalan kontrol testin kendisindeydi: haritadaki kutu doğru sayfayı açtı, test tek dosyada hiç görünmeyen "Select all" yazısını aradı; düzeltildi |
| Animasyonlar açıkken akış | soru, sekmeler arası gezinti, süpürme, sonuç, geri alma geçti; robotun hareketi iki kareyle doğrulandı |
| Kare süresi | emülatörde ortanca 89 ms (ekran kartı yok, yazılımla çiziyor); gerçek telefonda ölçülmedi |
| QA APK boyutu (bütün işlemci türleri) | 110.644.290 bayt (test-290: 103.958.791) |
| Gerçek telefon | doğrulanmadı |

## Önceki ölçüm: 2 Ocak 2027, `50c696e`

| Ölçüm | Sonuç |
|---|---|
| `full-checks`, `verify` | geçti |
| `device-qa` (API 34 emülatör) | 89/89 + depo testi geçti |
| Belge kalkanı (emülatör) | fatura adından, kurtarma kodu metninden, fiş ekran görüntüsü okunarak tanındı; sıradan ekran görüntüsü belge sanılmadı |
| Gerçek fişlerde yakalama oranı | ölçülmedi, gerçek telefonda doğrulanmadı |
| Yeni ekranların görünümü | yalnız emülatör denetimi; gözle bakılmadı |
| Satın alma | denenmedi, Play ürünü yok |
| `release-aab` | çalıştırılmadı |

## Önceki ölçüm: 31 Aralık 2026, `cee9615`

| Ölçüm | Önce (`561cf0f`) | Sonra (`cee9615`) |
|---|---|---|
| `full-checks` (denetçiler, 4 sürüm test + lint, izinler) | geçti | geçti (kodda 296 birim testi) |
| `verify` (QA APK) | geçti | geçti, `SLIM_QA_APK_BINARY_GATE_PASS` |
| `device-qa` (API 34 emülatör) | 83/83 | 84/84 + depo testi geçti |
| 16 KB hizalama (4 yerel kitaplık) | geçti | geçti |
| QA APK boyutu (bütün işlemci türleri bir arada) | 60.451.627 bayt | 60.475.196 bayt |
| 30.000 öğe eşleştirme (bilgisayarda birim testi) | ölçülmedi | 198 ms (rastgele), 9 ms (seri çekim), 114 ms (düz kare) |
| Galeri taramasında hacim sorgusu | fotoğraf başına bir sistem çağrısı | tarama başına bir |
| `release-aab` / `RELEASE_BINARY_GATE_PASS` | çalıştırılmadı | çalıştırılmadı (AdMob kimlikleri ve imza anahtarı yok) |
| Yayın paketi (AAB) boyutu | ölçülmedi | ölçülmedi |

Emülatör senaryosu 95 değil 84: satın alma senaryoları kalktı, ödül senaryoları geldi.

## Gerçek telefonda denenmeyenler
- Beş ödül: videoyu bitirme, erken kapatma, uçak modu
- Avrupa'daki izin formu
- Benzer fotoğraflar, kapalı göz, bulanık kare (modeller Play hizmetlerinden iner)
- Kalacak kareyi değiştirme, "Bu fotoğraf değişmiş" uyarısı
- Kalacak kareyi galeriden silip gruba dönme (31 Aralık koruması)
- Büyük orijinali galeriden silip 7 gün sonra küçük kopyaya bakma (31 Aralık koruması)
- Telefon tarihini ileri alıp Çöp'e bakma (31 Aralık koruması)
- 30.000+ fotoğrafta süre, ısı, bellek
- Çok düşük boş alanda Çöp'e taşıma ve video küçültme
- 16 KB sayfalı telefon
- SD kartlı telefon
