# Rakip, mağaza ve politika günlüğü

31 Aralık 2026. DOĞRULANDI: sayfa okundu (önbellek kopyası olabilir). DOĞRULANMALI: az sayıda yorum, arama sonucu ya da çıkarım. Mağaza metni kaynağı: [`store-assets/`](store-assets/README.md), yöntem `marketing-skills:aso`.

## Rakipler (ABD mağazası)

| Uygulama | İndirme, puan | Gelir | Yapay zekâ dili | Görünen şikâyetler (DOĞRULANMALI) |
|---|---|---|---|---|
| [Files by Google](https://play.google.com/store/apps/details?id=com.google.android.apps.nbu.files&hl=en_US) | 5B+, 4,5 | Reklam yok | "akıllı öneriler" | Temizle düğmesi çalışmıyor; silmeden önce görmek zor |
| [CCleaner](https://play.google.com/store/apps/details?id=com.piriform.ccleaner&hl=en_US) | 100M+, 4,5 | Reklam + satın alma | Yok | Galerim silindi iddiası; ödeyene de reklam |
| [AVG Cleaner](https://play.google.com/store/apps/details?id=com.avg.cleaner&hl=en_US) | 100M+, 4,6 | Reklam + satın alma | Yok | Reklam izlense de özellik kilitli; çok izin |
| [AI Cleaner](https://play.google.com/store/apps/details?id=com.aicleaner.clean.cleanstorage.ai&hl=en_US) | 10M+, 4,3 | Reklam + satın alma (yorumlardan) | "AI-powered" | Tarama takılıyor; klasör hariç tutma yok; reklam ve ücret pencereleri |

İndirme ve puanlar DOĞRULANDI. İlk tarama ve izin akışları mağaza sayfasında anlatılmıyor; uygulamalar kurulup denenmedi.

## Biz ve onlar

| Konu | Broomy AI | Durum |
|---|---|---|
| Geri alma | Çöp, 7 gün; ön seçili dosyalar geri alınabilir | Var |
| Silmeden önce görme | Tek tek önizleme, yan yana video | Var |
| Klasör hariç tutma | Ayarlar'da | Var |
| Reklam karşılığı ne açılıyor | Sayfada yazılı, "Şimdi değil" var, video yoksa ödül yine geliyor | Var |
| Tarama kaldığı yerden devam | Benzer fotoğrafta var | Var |
| Benzerlik hassasiyeti ayarı | Yok | P2 |
| Yorum ve puan | Sıfırdan başlıyoruz | En büyük açık |

## Google kuralları

| Konu | Sonuç | Etiket |
|---|---|---|
| [16 KB](https://developer.android.com/guide/practices/page-sizes) | 1 Şubat 2027'den sonra uyumsuz güncelleme yayınlanamaz; biz uyumluyuz | DOĞRULANDI |
| [Hedef API](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en) | Yeni uygulama API 36 ister; hedefimiz 36 | DOĞRULANDI |
| [Tüm dosyalara erişim](https://support.google.com/googleplay/android-developer/answer/10467955?hl=en) | Dosya yönetimi (bakım dahil) sayılıyor; temizleyici adıyla yok; medya erişimi geçersiz; çekirdek işlev açıklamada öne çıkmalı; form ve onay şart | DOĞRULANDI |
| [Ödüllü reklam](https://support.google.com/admob/answer/7313578?hl=en) | Ne yapılacağı ve ödül önceden yazılır, kullanıcı seçer, atlayabilir | DOĞRULANDI |
| [Beklenmedik reklam](https://support.google.com/googleplay/android-developer/answer/12271244?hl=en) | Bir işe başlarken tam ekran reklam yasak; bizde yalnız biten temizliğin "Bitti"sinden sonra | DOĞRULANDI |
| [Ön plan hizmeti](https://support.google.com/googleplay/android-developer/answer/13392821?hl=en) | Tür başına açıklama ve video; medya dönüştürme uygun; Nöbetçi bu hizmeti kullanmıyor | DOĞRULANDI |
| [Yapay zekâ içeriği](https://support.google.com/googleplay/android-developer/answer/14094294?hl=en) | Üreten uygulamalar için; biz yalnız sınıflandırıyoruz | DOĞRULANMALI |

## Öneri: mağaza girişi (uygulanmadı, sahibin onayı gerekir)
Politika gerekçeli, ASO dışı not: ilk cümle ve afiş dosya/depolama yönetimini söylemeli, fotoğraf ikinci sırada kalmalı.
- EN: "Broomy AI is a file and storage manager that finds what fills your phone and helps you clean it up."
- TR: "Broomy AI, telefonunu neyin doldurduğunu bulan ve temizlemene yardım eden bir dosya ve depolama yöneticisidir."
- Afiş: "Find what fills your phone." (şu an "Clean photos. Keep the best one.")
