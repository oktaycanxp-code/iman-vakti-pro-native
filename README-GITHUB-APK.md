# İMAN VAKTİ PRO — APK oluşturma (Android Studio kurmadan)

Bu paket Native Android/Kotlin + Jetpack Compose projesidir. Paket adı: `com.imanvakti.pro`.

## GitHub Actions ile APK oluşturma
1. GitHub'da yeni ve **Private** bir repository oluşturun.
2. Bu ZIP'in içindeki tüm dosya ve klasörleri repository'nin kök dizinine yükleyin. `.github` klasörünün de yüklendiğinden emin olun.
3. `Actions` sekmesine girin.
4. `Build İMAN VAKTİ PRO APK` iş akışını seçin.
5. `Run workflow` düğmesine basın.
6. İşlem tamamlanınca başarılı çalıştırmanın sayfasında `Artifacts` bölümünden `iman-vakti-pro-debug-apk` dosyasını indirin.
7. İndirilen artifact ZIP'ini açın. İçindeki `app-debug.apk` dosyasını telefona aktarın ve kurun.

## Önemli
- Bu paket APK değildir; APK'yı GitHub Actions derler.
- İlk derleme internet bağlantısı gerektirir.
- Debug APK test içindir; Play Store yayını için ayrıca imzalı release yapılandırması gerekir.
- Android 13+ bildirim izni ve Android 12+ kesin alarm izni kullanıcı tarafından verilmelidir.
