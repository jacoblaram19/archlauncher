# Üçüncü taraf varlıklar

## JetBrains Mono

`app/src/main/res/font/jbmono_regular.ttf`, `jbmono_medium.ttf`, `jbmono_bold.ttf`

Copyright (c) JetBrains s.r.o.
SIL Open Font License, Version 1.1 ile lisanslıdır.

- Kaynak: https://github.com/JetBrains/JetBrainsMono
- Lisans metni: https://github.com/JetBrains/JetBrainsMono/blob/master/OFL.txt

Font dosyaları depoya gömülüdür çünkü bazı cihazların (ör. Infinix X6873) kendi font
overlay'i Android'in `monospace` ailesini eziyor; `android:fontFamily="monospace"` o
cihazlarda çalışmıyor. Bu yüzden typeface doğrudan `res/font` kaynağından yükleniyor.
