# Palma Bugün

BOOX Palma 2 Pro (Android 15, 824 × 1648, renkli E Ink) için Bugün sayfası. Xteink'in okuduğu `brifing.txt` dosyasını okur, işaretleri `palma.txt` dosyasına yazar. Sekmeler: Gün, Alışkanlık (takviyelerle), Medya (okuyacaklarım, dinleyeceklerim, izleyeceklerim), Raf, Defter. Kitap sayfasında gün gün ilerleme ve kalemle not vardır; notlar özel depoda `kitapnotlari/` klasörüne yedeklenir.

- Test ve önizleme: `gradle test -Dbriefing=/yol/brifing.txt -Dout=/tmp/onizleme`
- APK: `PALMA_KEYSTORE=... PALMA_KEYSTORE_PASS=... gradle apk` (imza dosyası depoda durmaz)
- Yazı tipleri: Playfair Display ve Inter (OFL)
