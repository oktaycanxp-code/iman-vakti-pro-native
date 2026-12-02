# İMAN VAKTİ PRO — Native Android (Kotlin & Jetpack Compose)

Paket Adı: `com.imanvakti.pro`
Uygulama Adı: `İMAN VAKTİ PRO`

## APK Oluşturma ve Telefona Kurulum
1. **Android Studio (Ladybug veya üzeri)** ile `ImanVaktiPro-Android` klasörünü açın.
2. Gradle senkronizasyonunun tamamlanmasını bekleyin.
3. Gerçek cihazda test etmek için USB Hata Ayıklama açık Android telefonunuzu bağlayın ve **Run (Shift+F10)** butonuna basın.
4. APK oluşturmak için **Build > Build Bundle(s) / APK(s) > Build APK(s)** menüsünü kullanın veya terminalde `./gradlew assembleDebug` (ya da imzalı sürüm için `./gradlew assembleRelease`) komutunu çalıştırın.
5. Oluşan `app/build/outputs/apk/debug/app-debug.apk` dosyasını telefonunuza aktarıp kurun.
6. Kurulum sonrası telefonunuzdan **Pil > Kısıtlanmamış** ve **Alarmlar ve Hatırlatıcılar** izinlerini verin.
