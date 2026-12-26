# AGENTS.md — памятка для ИИ-агентов

Проект: PWA «Бонусные карты» (статический сайт без сборки) + нативное Android-приложение на Kotlin + Jetpack Compose.
Репозиторий: `https://github.com/AlexeyRulev/bonus-cards` (публичный).
Живой сайт: `https://alexeyrulev.github.io/bonus-cards/` (GitHub Pages, ветка `main`, папка `/`).
Текущая версия сайта: **1.2.1**. Android-приложение: **1.2.1** в `main` (исправления после релиза; последний релиз — **1.2.0**, тег `v1.2.0`, папка `android/`, [GitHub Release](https://github.com/AlexeyRulev/bonus-cards/releases/tag/v1.2.0)); тег `v1.2.1` ещё не поставлен.

## Как продолжить работу

1. Клонируйте репозиторий: `git clone https://github.com/AlexeyRulev/bonus-cards.git`.
2. Сайт: сборка не нужна, чистые HTML/CSS/JS. Открывайте `index.html` или поднимите локальный сервер (`python -m http.server`, `npx serve .`).
3. Для проверки Service Worker/установки/камеры нужен `localhost` или HTTPS.
4. Android: `cd android && ./gradlew :core:test :app:assembleDebug` (нужны JDK 17 и Android SDK 35). Подробности — в `android/README.md`.
5. После изменений закоммитьте и запушьте в `main` — GitHub Pages пересоберёт сайт сам (1–2 минуты), а workflow `Android` соберёт debug APK. Release APK/AAB собираются на теге `v*`.

## Карта файлов

- `index.html` — разметка: шапка, поиск, фильтры, сетка карт, полноэкранный просмотр (`#viewer`), форма (`#sheet` → `#cardForm`), меню (`#menu`), сканер (`#scanner`), тост.
- `styles.css` — все стили; тёмная тема; переменные в `:root`.
- `app.js` — вся логика в одном IIFE (`'use strict'`), без модулей и сборки.
  - Хранилище: `loadCards` / `saveCards` → `localStorage['bonus-cards-v1']`, `normalizeCard`, `uid`; при ошибке чтения — `storageCorrupt`, копия в `bonus-cards-v1-backup-corrupt-…`, блокировка сохранения/импорта/удаления/избранного; при невалидных картах — `invalidCardsCount` и копия `…-backup-invalid-…`. Событие `storage` синхронизирует вкладки.
  - Штрихкоды: `resolveCode` (определение формата), `formatLabel` (UPC-E для 6 цифр), `renderBarcode` / `renderQr` (6 цифр `UPC` → JsBarcode `UPCE`), `updatePreview`.
  - Список карт: `matchesFilter` (включая умный поиск), `visibleCards`, `render`, `buildTile`.
  - Комбобокс магазинов: `setupStoreCombo`, `openStoreList`, `chooseStore`, `filterStores`, `findStoreByName`, `syncStoreSelection`.
  - Умный поиск: `smartFold`, `smartKeys`, `smartMatches`, `smartStartsWith`, `smartExact`, `smartSpan` (раскладка QWERTY↔ЙЦУКЕН, латиница↔кириллица, визуальные двойники букв и цифр). Дублирует `SmartSearch.kt`.
  - Форма: `openSheet`, `closeSheet`, `submitForm`.
  - Просмотр: `openViewer`, `closeViewer`, `toggleFav`, wake lock.
  - Меню/установка/экспорт/импорт: `openMenuPanel`, `doInstall`, `exportCards`, `importFromText`.
  - Сканер: `openScanner` (защита от повторного запуска `scanOpening`/`scanToken`), `scanLoop`, `finishScan`, `mapScannedCode` (дублирует `ScannerFormat.kt`), `stopScanner` (вызывается и из `closeSheet`).
- `presets.js` — `window.CARD_PRESETS`: массив `{ name, color, format }`; сортировка по алфавиту в `app.js` (`alphaKey`, «ё» → «е»).
- `manifest.webmanifest` — PWA-манифест (`display: standalone`, иконки).
- `sw.js` — Service Worker: кэш `bonus-cards-v4`, список `ASSETS`; навигация на `privacy.html` не перехватывается.
- `vendor/` — `JsBarcode.all.min.js`, `qrcode.js` (локальные, без CDN — важно для офлайна).
- `icons/` — PNG-иконки.
- `android/` — нативное Android-приложение (Kotlin + Compose, без WebView, без разрешения `INTERNET`).
  - `android/core/` — чистый Kotlin/JVM: `Models.kt` (модели, поиск, сортировка, подписи, `findDuplicateByNumber`, `cleanScannedCode`), `SmartSearch.kt` (умный поиск: транслит, визуальные двойники, раскладка), `StorePresets.kt` (39 магазинов, синхронизируется тестом с `presets.js`), `BarcodeResolver.kt` (порт `resolveCode`), `BarcodeEncoder.kt` (ZXing), `ScannerFormat.kt` (`mapScannedCode`, `scannedCodeToast`; синхронизируется с `app.js`), `CardCodec.kt` (хранение с `StorageDecodeResult.Ok/Corrupt`, экспорт/импорт, слияние, `encodeBackupCompact`), `QrTransfer.kt` (перенос карт по QR: Base45 + deflate + CRC32, кадры и коллектор), `Settings.kt` (тема, сортировка, разбор настроек), `LumaRotator.kt` (поворот кадра для сканера). 67 JUnit-тестов: `./gradlew :core:test`.
  - `android/app/` — Compose UI: `MainActivity.kt` (тема из настроек, приём `ACTION_SEND`), `BonusCardsApp.kt` (оверлеи, SAF-экспорт/импорт/автобэкап, перенос по QR, тосты), `CardsViewModel.kt`, `ShareUtils.kt` (системное «Поделиться», буфер обмена, SAF), `data/CardStorage.kt` (`filesDir/cards.json`: `StorageLoadResult`, копии `cards.corrupt-…json`/`cards.invalid-…json`, замена через `.tmp`/`.bak`), `data/AppSettings.kt` (`SharedPreferences`: тема, сортировка, счётчики открытий, папка автобэкапа), `data/BackupFolder.kt` (запись копии в выбранную SAF-папку + `…prev.json`), `ui/` (`MainScreen`, `CardFormOverlay`, `ViewerOverlay`, `TransferOverlay`, `MenuOverlay`, `ScannerOverlay`, `QuickActions`, `BarcodeView`, `Components`, `Theme`, `SystemUi`, `BonusCardsApp`).
  - `android/README.md` — сборка, ключ подписи, RuStore, приватность.
  - `android/app/build.gradle.kts` — версия из `-PappVersionName` / `-PappVersionCode`; подпись релиза из переменных окружения `ANDROID_KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- `.github/workflows/android.yml` — CI: тесты + debug APK на push в `main`; на тег `v*` — подписанные release APK/AAB и GitHub Release (в релиз прикрепляются только APK и AAB, debug APK остаётся артефактом workflow).
- `privacy.html` — политика конфиденциальности для сайта и RuStore (не кэшируется SW; контакт leha.rulev.03@inbox.ru).
- `ROADMAP.md` — дорожная карта (планы по релизам Android 1.1, 1.2, 2.0, качество, RuStore, идеи). Обновляйте при изменении планов и отмечайте выполненное.
- `README.md`, `CHANGELOG.md`, этот файл.

## Важные правила и грабли

1. **Сохранение формы — только через событие `submit`.**
   Кнопка `#cardSaveBtn` имеет `type="submit"`. Обработчик `submit` обязан вызывать `e.preventDefault()`, иначе браузер перезагружает страницу (а без сети показывает ошибку). Нельзя вешать отдельный `click`-обработчик на `#cardSaveBtn` — карта сохранится дважды (именно этот баг был в 1.0).
2. **Список магазинов не открывается сам.** Он открывается только по кнопке-стрелке `#storeToggle` (полный алфавитный список) или при вводе текста в `#fName` (отфильтрованный список). Не добавляйте открытие на `focus`/`click` поля — на телефоне это тормозит и перекрывает форму.
3. **Порядок полей формы** (сверху вниз): магазин → номер карты → заметка → цвет карты → «Показывать в избранном» → формат штрихкода → превью → кнопки. При редактировании цвет и чекбокс избранного скрываются.
4. **Офлайн-кэш.** При изменении любого файла из списка `ASSETS` в `sw.js` обязательно поднимите версию кэша (`bonus-cards-v4` → `v5` и т.д.). Навигация в SW отдаётся из кэша мгновенно, свежая версия догружается в фоне (обновление применится при следующем открытии). Не добавляйте внешние CDN-скрипты/шрифты — приложение должно работать без сети.
5. **Версия приложения.** При заметных изменениях обновляйте строку в `init()` (`версия 1.2.1`), `CHANGELOG.md` и шапку этого файла.
6. **Хранилище.** Ключ `bonus-cards-v1` и схема карты — контракт с существующими пользователями и экспортом/импортом. Меняйте только обратно совместимо (новые поля — с дефолтами в `normalizeCard`).
7. **Формат штрихкода.** При добавлении карты выбор магазина из шаблона подставляет его цвет и формат; при редактировании существующей карты ни цвет, ни формат не меняются. Реальную проверку кодирования делает `resolveCode` + `JsBarcode`; 6 цифр в формате `UPC` — это UPC-E, в JsBarcode передаётся `UPCE`, подпись — через `formatLabel`.
8. **Тексты и язык** — русский, UTF-8 (файлы с кириллицей сохранять в UTF-8 без BOM).
9. **Внешние зависимости** — только локальные файлы в `vendor/`.
10. Секретов в репозитории нет и быть не должно.
11. **Умный поиск.** `android/core/.../SmartSearch.kt` и JS-функции `smart*` в `app.js` должны быть синхронны (одинаковые таблицы раскладки, визуальных двойников и транслитерации). При изменении обновляйте обе реализации, `SmartSearchTest.kt` и проверяйте сайт вручную: «озон», «ozon», «Ozon», «o3oh», «jpjy» находят «Озон»/`Ozon`; «lenta» и «ktynf» — «Ленту»; «pyaterochka» — «Пятёрочку».
12. **Форматы сканера.** `mapScannedCode` в `app.js` и `mapScannedCode` в `android/core/.../ScannerFormat.kt` синхронны (форматы ZXing/BarcodeDetector, UPC-E → 6 цифр, ITF только 14 цифр, предупреждения для `Code 93`/`Codabar`/неизвестных). После сканирования формат передаётся в форму, а не сбрасывается в `auto`. При изменении обновляйте `ScannerFormatTest.kt` и проверяйте сайт.
13. **Повреждённое хранилище.** `loadCards()` в `app.js` и `CardStorage.load()` + `CardCodec.decodeStorage()` в Android различают пустое хранилище (`Ok`) и ошибку чтения (`Corrupt`). Повреждённые данные копируются (`bonus-cards-v1-backup-corrupt-…` / `cards.corrupt-…json`), сохранение, импорт, избранное, удаление и автобэкап блокируются, показывается предупреждение. Невалидные отдельные карты считаются и тоже сохраняются в копию. Не возвращайте молчаливый `emptyList()` при ошибке.
14. **Гонка камеры на сайте.** `openScanner` защищён `scanOpening`/`scanToken`; `closeSheet` вызывает `stopScanner`; опоздавший поток `getUserMedia` сразу останавливается. Не убирайте эту защиту.
15. **Вкладки сайта.** Событие `storage` перечитывает карты и обновляет список/просмотр/предупреждение, чтобы вкладки не перетирали изменения.

## Android-приложение: правила и грабли

1. **Нет `INTERNET` в манифесте.** Не добавлять разрешение `INTERNET`, сетевые библиотеки, аналитику, рекламу, внешние CDN, сервисы Google Play (включая ML Kit). Только `CAMERA` и локальные зависимости (ZXing, CameraX). Проверка: `aapt dump permissions <apk>` или `apkanalyzer manifest permissions <apk>`.
2. **Логика — в `core`, UI — в `app`.** Резолвер, кодирование, экспорт/импорт, умный поиск и тексты живут в `core` и покрыты JUnit-тестами. При изменении `presets.js` тест `ModelsTest.presetsStayInSyncWithWebsitePresetsJs` упадёт, пока не обновите `StorePresets.kt` (и наоборот). `SmartSearch.kt` синхронизируется с `app.js` вручную (тест `SmartSearchTest`).
3. **Совместимость с сайтом.** Ключ хранения — `filesDir/cards.json` в формате `{app:"bonus-cards", version:1, cards:[...]}` с `id`/`createdAt`/`updatedAt`; экспорт — без служебных полей (`name, number, format, note, color, fav`). Формат резервной копии и тексты сообщений должны совпадать с `app.js`.
4. **UX формы как на сайте.** Список магазинов не открывается на фокус/клик поля — только стрелка (полный список) и ввод текста (фильтр). Порядок полей: магазин → номер → заметка → цвет → избранное → формат → превью → кнопки. При редактировании цвет и избранное скрыты, а выбор магазина не меняет формат карты. Сохранение срабатывает один раз (защита от двойного тапа — форма закрывается после сохранения).
5. **Клавиатура/тесты на Windows.** Путь с кириллицей или пробелами ломает загрузку тестовых классов JUnit — запускайте Gradle через ASCII-путь (junction: `mklink /J C:\temp\proj "…\Проект по умолчанию"`).
6. **Ключ подписи.** `android/keystore/` в `.gitignore`; `release.jks` и `keystore.properties` не коммитить. Секреты GitHub Actions: `ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Потеря ключа = невозможность обновить приложение в RuStore.
7. **Workflow.** Для пуша `.github/workflows/*` токену `gh` нужен scope `workflow` (`gh auth refresh -h github.com -s workflow`).
8. **Версия Android-приложения.** При релизе ставьте тег `vX.Y.Z`; на теге workflow собирает подписанные APK/AAB и создаёт GitHub Release. Номер сборки (`versionCode`) = `github.run_number`.
9. **Яркость в просмотре карты.** `ViewerOverlay` вызывает `KeepScreenOn()` и `KeepScreenBright()` (`SystemUi.kt`). Яркость окна (`WindowManager.LayoutParams.screenBrightness`) поднимается до 1.0 и обязательно восстанавливается в `onDispose`; системную яркость не трогаем (без разрешения `WRITE_SETTINGS`). На сайте браузер управлять яркостью не умеет — это только Android.
10. **Фонарик и вибрация в сканере.** `ScannerOverlay` получает `Camera` от CameraX и включает/выключает вспышку через `cameraControl.enableTorch(on)`; кнопка фонарика показывается только при `cameraInfo.hasFlashUnit()`, при закрытии сканера вспышка гасится. Вибрация — `Vibrator`/`VibratorManager` с `VibrationEffect.createOneShot(60)` (разрешение `VIBRATE` не нужно); ошибки вспышки и вибрации глушим, чтобы сканирование не прерывалось.
11. **Отмена удаления и предупреждение о дубликате.** `CardsViewModel.deleteCardReturning` / `restoreCard` — удаление с возвратом карты; тост с кнопкой («Вернуть») живёт `UNDO_TOAST_DURATION_MS` (5 с) вместо обычных 2,8 с. Дубликат ищет `findDuplicateByNumber(cards, number, excludeId)` (без пробелов/дефисов/скобок, регистр не важен; при редактировании `excludeId` = `editingId`); предупреждение показывается **после** успешного сохранения и ничего не блокирует.
12. **Перенос карт по QR-коду.** Протокол в `core/QrTransfer.kt`: резервная копия JSON (`CardCodec.encodeBackupCompact`) → deflate → Base45 → фрагменты по 600 символов; кадр `BCQ1:<номер>:<всего>:<CRC32>:<фрагмент>` состоит только из символов алфавитного режима QR (заглавные латинские буквы, цифры, знаки). Префикс `BCQ1` — версия протокола: при несовместимом изменении формата поднимайте её и обновляйте `QrTransferTest`. Экран-отправитель `TransferOverlay` держит экран включённым и ярким (`KeepScreenOn` + `KeepScreenBright`), чередует кадры каждые `TRANSFER_FRAME_DELAY_MS` (1,5 с); приёмник — `ScannerOverlay(continuous = true)`, копит кадры в `QrTransferCollector` (в любом порядке, повторы игнорируются) и отдаёт готовый JSON в `vm.importBackup` — слияние и защита от дублей те же, что у импорта файла. Никаких сетевых разрешений и серверов.
13. **Тема и цвета.** В `ui/Theme.kt` две палитры (`DarkPalette`, `LightPalette`) через `LocalPalette`; цвета берутся только через `@Composable`-геттеры (`BgColor`, `SurfaceColor`, `TextColor` и т.д.). В `BonusCardsTheme(darkTheme = ...)` передаётся результат `resolveDarkTheme(themeMode, isSystemInDarkTheme())`; `themeMode` хранится в `AppSettings` (`SharedPreferences` `bonus_cards_prefs`). Белый просмотр/перенос и чёрный сканер намеренно не зависят от темы; иконки системных панелей переключает `SetSystemBars`. Не используйте цветовые геттеры вне `@Composable` (включая лямбды `remember {}` — вычисляйте цвета заранее).
14. **Сортировка и счётчики открытий.** `CardSort` (`ALPHA`, `RECENT`, `FREQUENT`) и `sortCardsForDisplay` живут в `core/Models.kt` + `core/Settings.kt`, покрыты `SettingsAndSortTest`. Избранные всегда выше в `ALPHA`/`RECENT`; в `FREQUENT` сначала по числу открытий, затем избранные и название. Счётчик увеличивает `CardsViewModel.recordCardOpened` при открытии карты в просмотре; хранится в `AppSettings.openCounts()` с префиксом ключей `opens_` (схему `cards.json` не меняем). Выбор сортировки сохраняется в `card_sort`.
15. **«Прочие» и пустые состояния.** Фильтр «Прочие» показывается в `FilterRow`, только если `favoritesCount > 0`; при нуле избранных `VM.effectiveFilter`/`normalizeFilter` возвращают `ALL`. Пустой список «Прочих» (все карты в избранном) показывает отдельный текст в `EmptyState`.
16. **Поделиться, буфер обмена и SAF-автобэкап.** `ShareUtils.kt`: `shareText` открывает системное меню (`ACTION_SEND`), `extractSharedText` читает `EXTRA_TEXT` или `EXTRA_STREAM` (лимит 2 МБ) для `MainActivity` (манифест: `ACTION_SEND` c `application/json`/`application/octet-stream`, `launchMode="singleTop"`, после обработки `intent.action = null`). Автобэкап: `OpenDocumentTree` → `takePersistableUriPermission` → URI в `AppSettings`; `BackupFolder.write` ищет/создаёт `bonus-cards-backup-ГГГГ-ММ-ДД.json` через `DocumentsContract`, перед перезаписью сохраняет прошлую версию в `bonus-cards-backup-ГГГГ-ММ-ДД.prev.json` (если копирование не удалось — не перезаписывает текущую) и пишет в фоне одной очередью; `CardsViewModel.commit` вызывает `autoBackupIfEnabled()`, плюс ручное `saveBackupNow`. При `storageBlocked` автобэкап и импорт не запускаются. Никаких разрешений на хранилище и сети.
17. **Поворот экрана в просмотре.** `AllowScreenRotation()` в `SystemUi.kt` включает `SCREEN_ORIENTATION_FULL_SENSOR` на время `ViewerOverlay` и возвращает `PORTRAIT` в `onDispose`; в манифесте `configChanges="orientation|screenSize|screenLayout|keyboardHidden|smallestScreenSize|uiMode"`, чтобы поворот не пересоздавал активность и не сбрасывал зум/поворот. Сам штрихкод масштабируется `transformable` (щипок/перетаскивание) и кнопками `−`/`+`/`⟳`/`1:1` через `graphicsLayer`.
18. **Надёжность `CardStorage`.** `load()` возвращает `StorageLoadResult` (`corrupt`, `invalidCount`, `backupName`): копии исходника сохраняются как `cards.corrupt-…json` / `cards.invalid-…json`; если основного `cards.json` нет, читается `cards.json.bak`. `save()` пишет `.tmp` и заменяет через `Files.move` с `ATOMIC_MOVE`/`REPLACE_EXISTING`; запасной путь переносит старый файл в `.bak` и возвращает его при ошибке — не удаляйте старый файл до успешной записи нового. При `storageBlocked` `CardsViewModel.commit()`/`importBackup()`/`saveBackupNow()`/`autoBackupIfEnabled()` ничего не пишут, а UI показывает предупреждение и блокирует добавление.
19. **Меню и системные отступы.** `MenuOverlay` оборачивает нижнюю панель в `Box` с `windowInsetsPadding(WindowInsets.safeDrawing…)` сверху и снизу; заголовок и кнопка закрытия закреплены над прокручиваемым `Column`, чтобы не уезжать под статус-бар. Не возвращайте заголовок внутрь `verticalScroll`.
20. **Формат из сканера Android.** `ScannerOverlay` передаёт `onScanned(rawValue, rawFormat)` (имя формата ZXing), `BonusCardsApp` вызывает `mapScannedCode` и `scannedCodeToast`, а `CardFormOverlay` получает `ScannedCode?` и ставит номер и формат. Не сбрасывайте формат в `auto` и не передавайте только строку.

## Проверка перед коммитом

- Открыть форму «Добавить карту»: список магазинов закрыт; фокус/тап по полю магазина не открывает список; стрелка открывает полный алфавитный список; ввод текста — фильтрует; выбор магазина подставляет цвет/формат и переводит фокус на номер.
- Ввести номер, выбрать формат, увидеть превью; нажать «Сохранить» один раз — добавляется ровно одна карта, страница не перезагружается. То же по Enter.
- Проверить редактирование (выбор магазина не меняет формат), удаление, избранное, поиск, экспорт/импорт.
- Проверить UPC-E на сайте: формат `UPC`, номер из 6 цифр — превью строится, подпись «UPC-E».
- Проверить сканер: формат из сканера попадает в форму (QR из цифр остаётся QR); повторное нажатие «Сканировать» во время запроса камеры не открывает второй поток; закрытие формы отменяет запрос.
- Проверить повреждённое хранилище: в `localStorage['bonus-cards-v1']` положить невалидный JSON — показывается предупреждение, копия `bonus-cards-v1-backup-corrupt-…` сохранена, добавление/импорт заблокированы, исходные данные не затёрты.
- Проверить синхронизацию вкладок: изменить карты во второй вкладке — первая обновляет список.
- В консоли браузера нет ошибок.
- После пуша в `main` дождаться сборки Pages и проверить живой сайт (кэш SW обновится на втором открытии).

## Коммиты

- Один коммит — одно логическое изменение; сообщения на русском или в стиле Conventional Commits (`fix: ...`, `feat: ...`, `docs: ...`).
- История линейная в `main`; откат — `git revert <sha>` или `git reset --hard <sha>` + push (согласовать с владельцем).

## GitHub / доступы

- Аккаунт: `AlexeyRulev`. Локально может не быть `git` — тогда файлы можно менять через GitHub API (`gh api`), но предпочтительнее `git`.
- GitHub Pages включён в режиме «Deploy from a branch» (`main`, `/`), сайт публикуется штатно без workflow. Файл `.github/workflows/deploy-pages.yml` не нужен (и не отслеживается git).
- При пуше в `main` сайт обновляется автоматически.
