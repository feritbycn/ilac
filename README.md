# İlaç Takip

Çocuklar için ilaç saati hatırlatıcı (Android).

## Özellikler
- Birden fazla ilaç ekleme; her ilaçta **ilaç adı**, **kime verildiği**, **kaç saatte bir**.
- Her ilacın karşısında **alarm anahtarı** + saat seçici (ör. sabah 10:00).
- Alarm çalınca bildirimde iki düğme: **İlacı verdim ✓** ve **İlaç bitti**.
  - *İlacı verdim* → alarm susar, **aralık kadar sonra** (ör. 4 saat) otomatik yeni alarm kurulur.
  - *İlaç bitti* → önce **onay penceresi** açılır (yanlışlıkla basılmasın), onaylanırsa alarm **kalıcı olarak iptal** olur, ilaç "Biten ilaçlar"a taşınır.
- Cevap verilmezse alarm 10 dakikada bir tekrar çalar.
- Tam ekran alarm (kilit ekranında ve diğer uygulamaların üzerinde), alarm sesi seçimi, izin ayarları ekranı.
- Telefon yeniden başlasa alarmlar geri kurulur. Açık/koyu tema desteği.

## APK nasıl alınır
**Yol 1 – GitHub (bilgisayarsız):**
1. github.com'da yeni bir depo (repository) aç.
2. Bu klasörün içindeki **tüm dosyaları** (gizli `.github` klasörü dahil) depoya yükle.
3. Depoda **Actions** sekmesi → "APK derle" çalışır (2–4 dk). Bitince çalışmaya tıkla → en altta **IlacTakip-apk** → indir, zip'ten çıkan `app-debug.apk`'yı telefonda aç.
4. "Bilinmeyen kaynaklardan yükleme" izni isterse ver.

**Yol 2 – Android Studio:** klasörü aç → Build > Build APK(s).

## İlk kullanımda
- Bildirim iznini **izin ver** de (Android 13+).
- Bazı telefonlarda (Xiaomi, Huawei, Samsung vb.) Ayarlar'dan uygulamanın pil kısıtlamasını "Kısıtlama yok" yap; alarmların kaçmaması için.
