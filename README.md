# Arch Launcher

Arch Linux temalı, işlevsellik odaklı Android launcher. Tek ekran, drawer yok.

```
┌──────────────────────────────────────┐
│ [jlr@archphone ~]$ date              │
│ 18:22:15                             │  üst %25
│ cum 31 tem 2026                      │
│ [-------------C  o o ] 93%           │  pil = pacman progress bar
│ ♪ Şarkı — Sanatçı        |◀  ▶  ▶|   │  medya (varsa)
├───────────────────────────────┬──────┤
│ $ ls ~/fav                    │  ★   │
│   ▣   ▣   ▣                   │  #   │
│   ▣   ▣   ▣                   │  A   │  alfabe şeridi
│   ▣   ▣   ▣    4x3 = 12       │  B   │
│   ▣   ▣   ▣                   │ ...  │
│ ─────────────────────         │  Z   │
│   ▣  ▣  ▣  ▣   (dock)         │ [⌨]  │
└───────────────────────────────┴──────┘
```

## Kullanım

| Hareket | Sonuç |
|---|---|
| Alfabede parmağı basılı tutup sürükle | Sol taraf anında o harfin uygulamalarına döner, her harf geçişinde titreşim |
| Alfabedeki `★` | Favorilere dön |
| Sağ alttaki klavye butonu | Terminal promptu açılır (`$ te` → Telegram) |
| Enter | İlk sonucu başlatır |
| Ekranı aşağı çek | Bildirim paneli |
| Simgeye uzun bas | Değiştir / favoriden kaldır / uygulama bilgisi / kaldır |
| Boş slota bas | Uygulama seç |
| Arch logosuna bas (veya üst panele uzun bas) | Ayarlar |
| Saate bas | Alarm/saat uygulaması |

## Özellikler

- **12 favori** (4 satır × 3 sütun) + **4'lük dock** şeridi, hepsi düzenlenebilir
- **Alfabe şeridi**: sürüklerken harfler macOS dock'u gibi büyür (hedef büyür → isabet kolaylaşır),
  her harf geçişinde `EFFECT_TICK` titreşimi. Uygulaması olmayan harfler soluk.
- **Canlı arama**: yazdıkça filtreler; önce baştan eşleşenler, sonra içinde geçenler.
  Türkçe karakterler ASCII'ye indirgenir (`ş`→`s`, `ı`→`i` …), yani "sohbet" yazmak için
  Türkçe klavye şart değil.
- **Bildirim rozetleri** ve **medya kontrolü** — ikisi de tek izinle (`BadgeService`,
  NotificationListenerService). Kalıcı ve grup-özet bildirimleri sayılmaz.
- **Pil = pacman progress bar**. Şarjdayken `ILoveCandy` modu: pacman ağzını açıp kapatır.
- **Boot log**: cihaz açılışı başına bir kez, ~900 ms systemd tarzı çıktı. Dokununca atlanır.
- **Ayarlarda neofetch**: gerçek kernel sürümü, uptime, kurulu uygulama sayısı, çözünürlük.
- **10 gradyan** (arch, gruvbox, nord, dracula, tokyo-night, catppuccin, solarized, matrix,
  ubuntu, manjaro) veya kendi resmin — resim seçilirse varsayılan olarak bulanıklaştırılır
  (`RenderEffect`), bulanıklık ve karartma ayarlanabilir.
- **JetBrains Mono gömülü** — cihazın kendi font overlay'i "monospace" ailesini ezebiliyor
  (Infinix'te eziyor), o yüzden typeface doğrudan kaynaktan alınıyor.

## İzinler

| İzin | Ne için | Nereden |
|---|---|---|
| Bildirim erişimi | Rozetler + medya kontrolü | Ayarlar → `Bildirim erişimi` |
| Erişilebilirlik | Aşağı çekince bildirim paneli | Ayarlar → `Bildirim panelini açma` |
| VIBRATE | Alfabe titreşimi | otomatik |

`StatusBarManager.expandNotificationsPanel()` Android 9'dan beri gizli API listesinde;
önce o denenir, olmazsa erişilebilirlik servisine düşülür.

## Derleme

```sh
export JAVA_HOME=~/android-dev/jdk
~/android-dev/gradle/bin/gradle assembleDebug
~/android-dev/sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Varsayılan launcher yapmak için: Ayarlar → `Varsayılan launcher yap`.

- minSdk 31 (RenderEffect bulanıklığı için), targetSdk 34, Java 17, Gradle 8.7
- Kotlin/Compose yok; düz Java + custom View. Ağır olan iki parça (`AlphabetBar`, `PacmanBar`)
  doğrudan `Canvas`'a çiziyor.
