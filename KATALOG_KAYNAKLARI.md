# Katalog veri kaynağı

- Kurum: Türkiye İlaç ve Tıbbi Cihaz Kurumu (TİTCK)
- Liste: https://www.titck.gov.tr/dinamikmodul/85
- Tarih: 18 Aralık 2026
- Doğrudan Excel: https://titck.gov.tr/storage/Archive/2026/dynamicModulesAttachment/RuhsatlBeeriTbbirnlerListesi18.12.2026_3917f5ef-f1b0-459c-9505-edf7edbbcc01.xlsx
- Ürün bazlı kullanım belgeleri: https://www.titck.gov.tr/kubkt

`app/src/main/assets/drug_catalog.tsv` çevrimdışı katalogdur. Alanlar:
kimlik, ürün adı, etkin madde, barkod, durum, yaş grubu, alt yaş ayı, üst yaş ayı, KÜB/KT belge bağlantısı.
`-1`: belirtilmemiş sınır. `UNKNOWN`: yaş grubu veya durum belirlenmemiş. Barkod bulunmuyorsa liste satırından kimlik üretilir. Aynı barkod tekrar ederse ayrı kayıt kimliği kullanılır.
Asıl çalışma sayfasındaki 23.313 satırın hepsi ve diğer iki özel çalışma sayfasındaki 305 kayıt dahildir. Özel izin/tescil ve askı kayıtları için alarm kapalıdır.

Yaş kuralı bilgileri yalnızca elle kontrol edilen ürün/ambalaj kimliklerinde, `tools/build_catalog.py` içinde tam barkod, ürün adı öneki ve belge bağlantısıyla korunur. Bu sürümde:
- Çocuk formu: 2 ambalaj kaydı
- Yetişkin formu: 9 ambalaj kaydı
- Çocuk/yetişkin (yaş koşullu): 7 ambalaj kaydı
- Belirsiz: 23.600 kayıt (askı ve özel kayıtlar dahil)

Örneğin, bir pediatrik şurubun resmi ürün bilgisi yetişkin kullanımını da içeriyorsa yalnız çocuk olarak sınıflandırılmamıştır. Tıbbi uygunluk, kilo, etkileşim, hastalık ve ürünün diğer tüm özel koşullarını ayrıca gerektirir. Alarm oluşturma sırasında her ürün için kişinin kendi profesyonel talimatını doğrulaması istenir.

## Veriyi güncellemek
1. Resmi listeden yeni Excel dosyasını indirin.
2. Python 3 + openpyxl ile: `python3 tools/build_catalog.py <yeni-resmi-liste.xlsx>`
3. Yeni sayfa/kolon yapısını, ruhsat durumunu, barkod eşleşmelerini ve her yaş kuralının güncelliğini sağlık alanında yetkili bir uzmanla kontrol edin.
4. `CatalogStore.DATA_DATE`, doğrulama testlerindeki anlık görüntü toplamları ve kaynak belgesini güncelleyin.
5. Birim testlerini ve cihaz üzerinde alarm davranışını doğruladıktan sonra yeni uygulama sürümünü yayımlayın.
