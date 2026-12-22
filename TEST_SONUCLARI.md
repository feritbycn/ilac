# İlaç Takip 3.0 doğrulama

- Paketlenmiş katalog kontrolü: **başarılı** (23.618 benzersiz kayıt; durum sayıları ve belgeli 18 yaş kuralı doğrulandı).
- Android kaynak kodunun tamamı: **Kotlin 2.0.20 + Compose compiler 2.0.20 ile doğrudan derleme başarılı** (Android API 34 ve projenin Compose BOM sürümü 1.7.3 / Material3 1.3.0 bağımlılıkları kullanıldı; yalnızca Android Gradle'ın normalde ürettiği R kaynak kimliği, geçici derleme için temsil edildi).
- Android kaynak görselleri / XML: **AAPT2 compile başarılı**.
- JUnit: **4 test geçti**. Yaş grubu engelleri, kayıt kimlikleri, Türkçe arama, resmi katalog sayıları.
- Tam Gradle APK birleştirme ve imzalama süreci bu ortamda doğrulanmadı; Gradle bağımlılıklarının indirilmesi uzun sürdü. APK oluşturmak için kaynak içindeki GitHub Actions iş akışı kullanılabilir.
- Fiziksel Android cihaz üzerinde alarm sesi, izin geçişleri, yeniden başlatma ve silme davranışı henüz test edilmedi. Gerçek ilaç planında kullanmadan önce README'deki cihaz senaryolarını uygulayın.
