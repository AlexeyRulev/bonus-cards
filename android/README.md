# Бонусные карты — нативное Android-приложение

Нативное приложение на Kotlin + Jetpack Compose для хранения бонусных карт. Полный офлайн: **в манифесте нет разрешения `INTERNET`**, нет рекламы, аналитики и серверов. Единственное разрешение — `CAMERA` (необязательный офлайн-сканер штрихкодов). Приложение готово к публикации в RuStore.

Пакет: `ru.alexeyrulev.bonuscards`, название: «Бонусные карты», minSdk 26 (Android 8.0), target/compileSdk 35.

## Возможности

- Сетка карт, умный поиск по названию / номеру / заметке (без учёта раскладки, алфавита и похожих букв: «ozon», «o3oh», «jpjy» и «озон» находят «Озон»), фильтры «Все», «★ Избранное», «☆ Прочие».
- Добавление, редактирование, удаление, избранное, заметки, 9 цветов карты.
- 39 шаблонов магазинов (тот же список, что на сайте) с выпадающим списком и подсветкой совпадений.
- Штрихкоды на ZXing локально: авто, Code 128, EAN-13, EAN-8, UPC-A / UPC-E, Code 39, ITF-14, QR-код.
- Полноэкранный показ карты для сканера: белый экран, крупный штрихкод, экран не гаснет, яркость окна поднимается до максимума и возвращается прежней при закрытии.
- Офлайн-сканер камеры (CameraX + ZXing, без сервисов Google) прямо в форме карты: кнопка фонарика (если у камеры есть вспышка), вибрация при распознавании кода.
- Удаление с отменой: тост «Карта «X» удалена» с кнопкой «Вернуть» (5 секунд).
- Предупреждение о дубликате номера: если номер уже есть у другой карты — показать тост после сохранения, не блокируя его.
- Экспорт и импорт резервной копии JSON через системный выбор файлов (SAF). Формат полностью совместим с веб-версией: копию с сайта можно импортировать в приложение и наоборот.
- Данные хранятся только во внутренней памяти приложения (`filesDir/cards.json`), резервное копирование в облако отключено (`allowBackup="false"`).

## Структура

```
android/
├─ core/                         — чистый Kotlin/JVM без Android (тестируется обычным JUnit)
│  └─ src/main/kotlin/ru/alexeyrulev/bonuscards/core/
│     ├─ Models.kt               — Card, CardDraft, фильтры, сортировка, подписи и счётчики
│     ├─ SmartSearch.kt          — умный поиск: транслит, визуальные двойники, раскладка (дубль в app.js)
│     ├─ StorePresets.kt         — 39 шаблонов магазинов (сверяются тестом с presets.js)
│     ├─ BarcodeResolver.kt      — определение формата и контрольные цифры (порт resolveCode)
│     ├─ BarcodeEncoder.kt       — кодирование через ZXing
│     ├─ CardCodec.kt            — хранение, экспорт/импорт, слияние без дублей
│     └─ LumaRotator.kt          — поворот Y-канала кадра для сканера
├─ app/                          — Android-приложение (Compose, Material 3)
│  └─ src/main/java/ru/alexeyrulev/bonuscards/
│     ├─ MainActivity.kt         — одно Activity, edge-to-edge, splash screen
│     ├─ CardsViewModel.kt       — состояние карт, поиск, фильтр, импорт/экспорт
│     ├─ data/CardStorage.kt     — атомарная запись cards.json
│     └─ ui/                     — экраны и компоненты (тема, список, просмотр, форма, меню, сканер)
├─ keystore/                     — НЕ в репозитории: ключ подписи (см. ниже)
├─ gradlew / gradlew.bat         — Gradle Wrapper 8.11.1
├─ gradle/libs.versions.toml?    — нет, версии зависимостей в build.gradle.kts
└─ build.gradle.kts, settings.gradle.kts, gradle.properties
```

## Сборка

Нужны JDK 17 и Android SDK (platform 35, build-tools 35.0.0). Android Studio не обязательна.

```bash
cd android
./gradlew :core:test :app:assembleDebug
```

На Windows: `gradlew.bat :core:test :app:assembleDebug`.

Готовый APK: `android/app/build/outputs/apk/debug/app-debug.apk`.

Если проект лежит в пути с кириллицей или пробелами и JUnit не находит тестовые классы — запускайте сборку через путь без кириллицы (символическая ссылка / junction на Windows: `mklink /J C:\temp\proj "C:\...\Проект"`).

### Сборка в GitHub Actions

Workflow `.github/workflows/android.yml`:

- на каждый push в `main` и вручную (`workflow_dispatch`): тесты `:core:test`, debug APK, артефакт `bonus-cards-debug-apk`;
- на тег `v*`: дополнительно подписанные release APK и AAB, проверка подписи через `apksigner`, артефакт и GitHub Release с файлами.

Версия для тега `v1.0.0` → `versionName = 1.0.0`, `versionCode = номер запуска workflow`.

## Ключ подписи и секреты

Release-ключ хранится **только локально** в `android/keystore/` (папка в `.gitignore`) и в секретах GitHub Actions. Никогда не коммитьте `*.jks`, `keystore.properties` и пароли.

Создание ключа (один раз):

```bash
keytool -genkeypair -v -storetype PKCS12 -keystore android/keystore/release.jks \
  -alias bonuscards -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=Alexey Rulev, OU=Bonus Cards, O=AlexeyRulev, L=Moscow, ST=Moscow, C=RU"
```

Секреты репозитория (`Settings → Secrets and variables → Actions`):

| Секрет | Значение |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | `base64 -w0 android/keystore/release.jks` (Windows: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("...\\release.jks"))`) |
| `KEYSTORE_PASSWORD` | пароль хранилища |
| `KEY_ALIAS` | `bonuscards` |
| `KEY_PASSWORD` | пароль ключа (в PKCS12 совпадает с паролем хранилища) |

**Обязательно сохраните резервную копию `release.jks` и паролей в надёжном месте.** Без ключа нельзя выпустить обновление для уже установленного приложения (RuStore и Android проверяют подпись). Файл `android/keystore/keystore.properties` содержит пароли для локальной сборки и не должен попадать в git.

Локальная подписанная сборка: положите `release.jks` и `keystore.properties` в `android/keystore/` и запустите

```bash
./gradlew :app:assembleRelease :app:bundleRelease -PappVersionName=1.0.0 -PappVersionCode=1
```

## Публикация в RuStore

1. Соберите подписанный release AAB (`app-release.aab`) или APK — они появляются на GitHub Release по тегу `v1.0.0`.
2. Зарегистрируйте аккаунт разработчика в [RuStore Console](https://console.rustore.ru/) (это делает владелец аккаунта).
3. Создайте приложение: название «Бонусные карты», пакет `ru.alexeyrulev.bonuscards`, категория «Инструменты» / «Покупки», бесплатно.
4. Загрузите AAB (рекомендуется) или APK, заполните описание и укажите ссылку на политику конфиденциальности: https://alexeyrulev.github.io/bonus-cards/privacy.html
5. Приложите скриншоты (список карт, карта в полноэкранном просмотре, форма добавления, сканер). Возрастной рейтинг 0+, реклама отсутствует.
6. Пройдите модерацию.

### Политика конфиденциальности

Опубликована страницей сайта (источник — `privacy.html` в корне репозитория): https://alexeyrulev.github.io/bonus-cards/privacy.html

Кратко: приложение не собирает и не передаёт данные, работает без разрешения `INTERNET`; все карты хранятся только на устройстве; камера используется только для распознавания штрихкодов на устройстве; резервные копии создаются и загружаются только по явному действию пользователя. Контакт: leha.rulev.03@inbox.ru.

### Контакты разработчика для карточки

- Имя: Алексей Рулев (Alexey Rulev)
- Email: leha.rulev.03@inbox.ru
- Политика конфиденциальности: https://alexeyrulev.github.io/bonus-cards/privacy.html

### Описание для магазина (черновик)

> Все бонусные карты в одном приложении. Штрихкоды и QR-коды, полноэкранный показ для сканера, избранное, поиск, заметки, 39 популярных магазинов, офлайн-сканер камерой и резервная копия. Приложение полностью работает без интернета и не запрашивает сетевых разрешений: ваши карты остаются только на вашем устройстве. Без рекламы и регистрации.

## Безопасность и приватность

- В `AndroidManifest.xml` нет `<uses-permission android:name="android.permission.INTERNET" />` — приложение физически не может выйти в сеть.
- `allowBackup="false"` и правила `data_extraction_rules.xml` исключают облачную копию и перенос данных.
- Экспорт/импорт — через SAF (`CreateDocument` / `OpenDocument`), импорт ограничен 2 МБ.

## Проверка перед релизом

- `:core:test` — 45 тестов (резолвер, кодирование/декодирование ZXing, кодек, пресеты, умный поиск, дубликаты номеров, поворот кадра).
- На телефоне: добавить карту (список магазинов не открывается по фокусу; стрелка — полный список; ввод — фильтр; выбор магазина подставляет цвет/формат и переводит фокус на номер), сохранить один раз, открыть карту (яркость экрана поднимается до максимума, после закрытия возвращается прежняя), избранное, редактирование, удаление (в тосте «Вернуть» возвращает карту), поиск, экспорт/импорт, сканер (кнопка фонарика включает/выключает вспышку, при распознавании — вибрация), добавить карту с уже существующим номером (предупреждение в тосте, карта сохраняется).
- `apkanalyzer manifest permissions app-debug.apk` (или `aapt dump permissions`) — только `android.permission.CAMERA`.
