# QA APK imza düzeni

GitHub Actions tarafından üretilen test APK'sı ile Google Play'e gönderilecek
release AAB aynı uygulama değildir ve aynı anahtarı kullanmaz.

## QA APK

- Paket kimliği: `com.bangiapps.aicleaner.qa`
- Görünen ad: `Phone Cleaner AI Robot`
- Anahtar: `keystore/ci-test.jks`
- Sertifika SHA-256:
  `34:F3:7E:50:70:CB:F2:55:59:B5:98:B9:8E:A8:FE:6E:0F:3E:61:E6:F0:D7:6B:03:32:97:DE:65:41:66:32:EE`

QA anahtarı yalnız `.qa` paketini imzalar. Bu anahtar bilerek repoda tutulur;
production veya Google Play anahtarı değildir. Böylece her GitHub Actions
çalıştırması aynı sertifikayı kullanır ve yeni QA APK, önceki QA APK'nın üzerine
veri silmeden güncelleme olarak kurulabilir.

`QA` yalnız paket kimliğinde kalır; kullanıcıya görünen uygulama adına eklenmez.
Test ve Play uygulaması cihazda yan yana bulunursa paket kimlikleri farklıdır.

## Yerel debug yapısı (v39'da değişti)

Yerel `debug` yapısı artık ayrı bir kimlik kullanır: `com.bangiapps.aicleaner.debug`.

v39 öncesinde `debug` ve `qa` aynı `.qa` kimliğini paylaşıyordu. İkisi de aynı
QA sertifikasıyla imzalandığı için cihazda birbirinin üzerine kuruluyordu ve
`debuggable`, küçültülmemiş bir APK, doğrulanmış slim QA APK'sının yerine
geçebiliyordu. Artık `debug`, `qa` ve Play paketi cihazda yan yana durabilir.

## Google Play release AAB

- Paket kimliği: `com.bangiapps.aicleaner`
- QA suffix'i yoktur.
- Yalnız GitHub Secrets içindeki gerçek upload keystore ile imzalanır.
- `release` yapılandırması QA anahtarına düşmez.
- İlk Play AAB gönderilmeden önce upload keystore oluşturulmalı, güvenli biçimde
  yedeklenmeli ve sonraki bütün sürümlerde aynı anahtar kullanılmalıdır.

CI üç değeri karşılaştırır: kaynakta sabitlenen sertifika parmak izi, depodaki
QA keystore'dan `keytool -exportcert` ile çalışma anında hesaplanan parmak izi
ve üretilen APK'dan `apksigner --print-certs` ile okunan parmak izi. Üç değer
aynı değilse iş akışı başarısız olur.

Yerel denetleyici Linux/macOS'taki uzantısız `apksigner` ile Windows Android
SDK'daki `apksigner.bat` / `apksigner.exe` biçimlerini birlikte destekler.

Ham `apksigner` çıktısı CI günlüğüne yazılır. Çıktı biçimi değişirse parmak
izinin okunamaması ile gerçekten farklı bir sertifika kullanılması ayrı hata
mesajlarıyla raporlanır.
