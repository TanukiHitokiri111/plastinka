# Пластинка (Android) — порт-аналог PureMusic «Н.Музыка» (illaitar/puremusicios)

Референс: `/home/zxcv/puremusicios-ref` (iOS, Swift 6 + C, ~133 тыс. строк, 16 пакетов, лицензии НЕТ —
код не копируем дословно, повторяем идеи/алгоритмы и пишем свой код на Kotlin).
Цель: локальный музыкальный плеер для Android. Свои файлы, librarary-first, без App Store / без подписки.

## Что делает оригинал (16 пакетов)
Core, Packer (Opus/CAF), Sourcing (YouTube/InnerTube, Яндекс, SoundCloud, Bandcamp, IA, Jamendo),
Downloader, Library (SQLite, schema v17), Recognizer (метаданные/обложки), Player (gapless,
real-time C DSP), Equalizer (10 полос, AutoEQ 795 профилей, Koyama line search, LUFS),
Analysis (BPM/ключ/Camelot), Separation (CoreML HTDemucs), Mashup (13 стилей), LiveCover,
Shazam (распознавание), Repacker, Settings, Presentation (FuzzySearch, модели экранов).

## Маппинг iOS → Android
| iOS | Android |
|---|---|
| SwiftUI | Jetpack Compose (Material3) |
| GRDB (SQLite) | SQLiteOpenHelper / Room |
| AVFoundation + PLRenderUnit (C) | Media3 ExoPlayer (Opus, gapless) + AudioProcessor (свой DSP) |
| AudioToolbox Opus/CAF | MediaCodec Opus + Ogg/Matroska (ExoPlayer читает Opus нативно) |
| Vision/CoreML HTDemucs | ONNX Runtime Android (demucs onnx) — этап 3 |
| Keychain / UserDefaults | EncryptedSharedPreferences / DataStore |
| SideStore, 7-дневная подпись | обычная APK-установка (подпись наша, keystore) |
| Shazam Kit | own fingerprint / ShazamIO — этап 3 |

## Этапы
### Этап 1 — MVP (вертикальный срез, собирается APK)
1. Gradle-каркас: Kotlin 2.0.21 + Compose (BOM 2024.09.00) + Material3, minSdk 26, targetSdk 34,
   package `ru.tanukihitokiri.plastinka`.
2. Библиотека: SQLite (`track`: id, title, artist, album, duration_ms, path, size, sample_rate,
   bitrate, added_at, bucket) + сканирование MediaStore.Audio (READ_MEDIA_AUDIO/READ_EXTERNAL_STORAGE)
   при первом запуске; инкрементальное обновление.
3. Поиск: порт `FuzzySearch.swift` (873 строки): RU↔EN фонетика/транслит, QWERTY↔ЙЦУКЕН раскладка,
   Damerau-Levenshtein с лимитом, ранжирование по релевантности. Плюс JUnit-тесты (≥20 кейсов:
   «плейбой карти»→Playboi Carti, «тентасион»→XXXTentacion, «rbyj»→Кино, опечатки, приоритет точного).
4. Плеер: Media3 ExoPlayer (gapless), очередь, play/pause/next/prev/seek, shuffle/repeat.
5. UI (Compose, тёмная тема, жёлтый акцент, стиль как у «Н.Музыки»): «Моё» (список/артисты/альбомы),
   «Треки» (поиск + список), «Сейчас играет» (обложка, метаданные, прогресс, мини-плеер снизу).
6. Эквалайзер: `android.media.audiofx.Equalizer` на audioSessionId (вкл/выкл + пресеты) — этап 1.
7. Сборка: `assembleDebug` → APK; проверка установки на эмулятор AVD noir34 (API 34) + скриншот.

### Этап 2 — источники и скачивание
YouTube (InnerTube), SoundCloud, Bandcamp, Internet Archive, Jamendo, Яндекс Музыка (импорт лайков/плейлистов,
WebView-логин), скачивание с байт-кэшем, перепаковка в Opus (MediaCodec), «не хуже 0.8×».

### Этап 3 — продвинутое
Свой DSP-эквалайзер (10 полос, biquad), AutoEQ-каталог, LUFS-нормализация, «Громче» + лимитер,
Koyama line search, BPM/ключ/Camelot, кроссфейды, HTDemucs (ONNX), стили (Nightcore/Slowed/8D/акапелла),
тексты LRCLIB, распознавание, статистика, плейлист дня, подкасты.

## Окружение сборки (zxc)
- JAVA_HOME=/home/zxcv/devtools/jdk17
- ANDROID_HOME=/home/zxcv/devtools/android-sdk (platforms: android-34, android-36; build-tools: 34.0.0, 35.0.0, 36.0.0)
- Gradle 8.10.2 (дистрибутив в ~/.gradle/wrapper/dists), AGP 8.8.0 (кэш), в `game-apk` есть рабочий `gradlew`.
- Compose в кэше НЕТ — тянется с dl.google.com (проверено: 200 OK). Перед сборкой снять прокси-env.
- Keystore: /home/zxcv/game-apk/keystore/games.jks (alias games, пасс games2026) — для release.
- Эмулятор: `systemd-run --user --scope -p MemoryMax=10G ... emulator -avd noir34 -no-window -gpu swiftshader_indirect`
  (из чата emulator ест >4 ГБ и ООМ-ится); adb в ANDROID_HOME/platform-tools.
