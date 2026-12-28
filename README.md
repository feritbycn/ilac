# İlaç Takip 3.3 – Android kaynak kodu

Önceki İlaç Takip projesi üzerinde geliştirilmiş aile ilaç **hatırlatma** uygulaması. Android paket adı ve önceki imzalama dosyası korunmuştur.

## Yenilikler
- **Bugün:** Yeni alarm, sıradaki hatırlatma, aktif ve biten planlar. Aktif veya biten ilacın detayında silme onayı.
- **İlaçlar:** Çevrimdışı TİTCK kataloğunda ürün adı, etkin madde veya barkod arama; yaş grubu, özel kayıt ve ruhsat durumu filtreleri. Katalogdan ürün → kişi → reçetedeki tekrar aralığı → alarm saati → kaydet.
- **Kişiler:** Çocuk/yetişkin profili, doğum tarihi, yaş, kilo ve not; profilden doğrudan katalog seçimi. Profili silerken ilaç planları ve geçmişi kalıcı olarak kaldırılır; planların alarmları, bildirimleri iptal edilir.
- **Aynı saatte birden fazla ilaç:** Alarm ekranında hepsi listelenir; tek tek ya da onaylı **Hepsini verdim ✓** ile işaretlenir, her doz geçmişe ayrı yazılır.
- **Saat sabit kalsın:** 24 saatte bir (veya tam gün) aralıklarda kutucuk işaretlenirse alarm, doz geç işaretlense de hep kurulan saatte çalar.
- **Geçmiş:** Kişiye göre verilen/bitirilen ilaçlar.
- **Ayarlar:** Alarm ve ses, izinler, görünüm ayrı alt menüler. Zil sesi ve ekran düzeni açılır seçimle yönetilir. Önceki zil sesleri, titreşim, test, tekrar hatırlatma, temalar ve düzenler korunur.
- Katalogda bulunmayan ürünler için tekrar kullanılabilir özel kayıt. Özel kayıt silinebilir; resmi katalog değiştirilmez. Katalog kaydının silinmesi mevcut kişisel planı otomatik silmez.
- Başka kişiye ekle işlemi eski reçete aralığını kopyalamaz; yeni kişi için ayrı plan ve doğrulama gerektirir.
- Android 12+ kesin alarm izni kontrolü; yeni katalog alarmları için izin gerekir. Eski alarmlarda izin yoksa yaklaşık alarm kullanılabilir, gecikme ihtimali vardır. Android ayarlarından gerekli izinlerin açık olduğunu kontrol edin.

## Katalog ve tıbbi güvenlik
Kaynak: Türkiye İlaç ve Tıbbi Cihaz Kurumu (TİTCK), **18.12.2026** Ruhsatlı Beşeri Tıbbi Ürünler Listesi.
Bu kaynak sürümü 23.618 ürün/ambalaj kaydı içerir (23.313 ruhsat listesindeki satır + 160 geçici izinli alerjen + 145 tescil belgeli radyofarmasötik).
22.469 ruhsatı askıda olmayan, 843 askıya alınmış, 1 durum bilgisi belirsiz, 305 özel izin/tescil kaydı.
Askıdaki, durum bilgisi bilinmeyen ve özel izin/tescil kayıtları arama sonuçlarında bilgi amaçlı görünür ancak alarm planı oluşturulamaz.

Ruhsat listesi tek başına yaşa ve kişiye uygunluk vermez. Sadece **18 ambalaj kaydına** ait yaş grubu/sınırları ürün bazındaki resmi KÜB/KT belgelerinden başlangıç için kontrol edilmiştir. Diğer ürünlerin yaş durumu bilinmiyor olarak işaretlenir. Şurup/tablet gibi form adından veya etkin maddeden otomatik yaş sınıflandırması yapılmaz.
Bilinen yaş filtresinde uyumsuz kişi seçimi kapalıdır. Yaş sınırı için doğum tarihi gerekli olabilir. Yaş bilgisi doğrulanmamış ürünler için kullanıcı yalnız o kişiye özel mevcut hekim/eczacı talimatını doğrulayarak hatırlatma kaydı oluşturabilir. Bilinen bir yaş filtresini bu onayla aşamaz.
Uygulama teşhis, tedavi veya doz/tekrar süresi önermez. Reçete doğrulaması, kullanıcının bildirimi olup tıbbi doğrulama hizmeti değildir. Yaş filtresi hiçbir zaman genel kullanım uygunluğu anlamına gelmez.

Katalog çevrimdışı anlık görüntüdür, otomatik güncellenmez. Kaynaklar ve yeni verinin hazırlanması: **KATALOG_KAYNAKLARI.md**.

## Mevcut veriler
Önceki sürümün SharedPreferences anahtarları ve eski JSON alanları korunmuştur; yeni kişi türü, doğum tarihi, sabit kişi kimliği ve katalog kimliği alanları gerektiğinde varsayılan değerlerle yüklenir. Eski çocuk profilleri çocuk olarak açılır; kişi düzenleme ekranından güncellenebilir. Eski ilaçlar silinmez ve katalog dışı eski kayıt olarak çalışır. Güncelleme öncesinde mevcut uygulamanın verilerini yedekleyin. Aynı paket, imza ve daha yüksek sürüm kodu ile güncel APK'yı kurun.

## APK oluşturma
### GitHub
1. ZIP'i açın, içindeki tüm dosyaları mevcut GitHub deponuza yükleyin (gizli `.github` dahil).
2. **Actions → APK derle** iş akışını çalıştırın. JDK 17, Gradle 8.9, Android SDK 34 kullanılır; katalog birim testleri ve debug APK derlenir.
3. Başarılı olursa **IlacTakip-apk** artifact'ından `IlacTakip.apk` dosyasını indirin. Ana dalda önceki iş akışı gibi `latest` sürümü yayımlanır.
4. Kurulumdan sonra izinleri kontrol edin ve gerçek ilaç planına güvenmeden önce test amaçlı alarmı kilit ekranı ve yeniden başlatma senaryolarında doğrulayın.

### Android Studio
SDK 34 ve JDK 17 ile projeyi açıp Gradle Sync → Build APK(s) yapın.
Komut: `gradle testDebugUnitTest assembleDebug`.

## Doğrulama
- `python3 tools/verify_catalog.py`: gömülü ürün listesi, benzersiz kimlikler, durum ve yaş kuralı sayıları.
- `CatalogRulesTest`: çocuk/yetişkin yaş kısıtları, Türkçe arama, eski/sabit kişi kimliği ve paketli katalog.
- Telefonda ayrıca kontrol: kişi ekle/düzenle, çocuk formuna yetişkin atamayı dene (engellenmeli), yetişkin formuna çocuk atamayı dene (engellenmeli), belirsiz üründe doğrulamasız kaydetmeyi dene (engellenmeli), alarm oluştur, aktif planı sil, kişiyi ve bağlı planlarını sil; bildirim ve geçmişte kalmadığını kontrol et.
