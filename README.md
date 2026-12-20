# ChatGameSolver (Fabric 1.21.1)

Sohbet oyunu mesajını görünce önceki 5 + sonraki 5 satırı okuyup soruyu cevaplar.

## Derleme
GitHub'a yükle -> Actions -> `build` -> Artifacts içinden jar'ı indir.
Veya yerelde: `gradle build` (Java 21) -> `build/libs/chatgamesolver-1.0.0.jar`

## Gerekenler
Fabric Loader 0.16+, Fabric API (1.21.1)

## Yazı yazma oyunları
"Yaz: abc123", "Şunu yazın: abc123" veya "abc123" yazın gibi satırlarda metni olduğu gibi chate yollar.

## Yazım düzeltme oyunları
"Bu kelimeyi doğru şekilde yaz: inşha" -> `inşa` yollar. Önce `corrections` listesine, sonra kelime dosyasına
(en yakın kelime), o da yoksa Claude API'ye bakar.

## Ayarlar: config/chatgamesolver.json
- `triggers`: sohbet oyunu başladı sayılacak kelimeler
- `qa`: "anahtar kelimeler" -> cevap (oyunda `/cgs ekle "anahtar" cevap`)
- `anthropicApiKey`: doluysa bilgi soruları için Claude API kullanılır
- `delayMs`: cevap gecikmesi
- Kelime çözme için `config/chatgamesolver_words.txt` (satır başı bir kelime)

## Komutlar
/cgs on | off | reload | ekle "anahtar" cevap

Not: Birçok sunucu otomatik cevap vermeyi yasaklar; kullanmadan önce sunucu kurallarını kontrol et.
