# Что заливать на GitHub

Все пути — от корня репозитория. Всего **14 файлов**.

## Корень

| Файл | Зачем |
|---|---|
| `settings.gradle.kts` | подключает модуль `:app` |
| `build.gradle.kts` | версии AGP и Kotlin |
| `gradle.properties` | настройки Gradle |
| `.gitignore` | чтобы не тащить `build/` |
| `README.md` | инструкция |
| `FILES.md` | этот файл |

## Сборка

| Файл | Зачем |
|---|---|
| `.github/workflows/build.yml` | GitHub Actions собирает APK |
| `gradle/wrapper/gradle-wrapper.properties` | версия Gradle 8.7 |

> ⚠️ Папка `.github` начинается с точки — GitHub её не показывает в вебе, но она работает.
> Если заливаете через веб-интерфейс: **Add file → Create new file** → в поле имени введите
> `.github/workflows/build.yml` целиком (со слешами) — папки создадутся сами.

## Модуль app

| Файл | Зачем |
|---|---|
| `app/build.gradle.kts` | зависимости, Shizuku, AIDL |
| `app/proguard-rules.pro` | keep-правила |
| `app/src/main/AndroidManifest.xml` | разрешения, `<queries>` с Shizuku |
| `app/src/main/aidl/ru/mcclicker/IClickService.aidl` | интерфейс к процессу-инжектору |
| `app/src/main/res/values/strings.xml` | имя приложения |
| `app/src/main/java/ru/mcclicker/MainActivity.kt` | экран настроек |
| `app/src/main/java/ru/mcclicker/OverlayService.kt` | кружок + прицел + цикл кликов |
| `app/src/main/java/ru/mcclicker/ShizukuBridge.kt` | вся логика Shizuku |
| `app/src/main/java/ru/mcclicker/ClickService.kt` | инъекция ЛКМ (uid 2000) |

## Если обновляете старый репозиторий

Заменить целиком (старые версии ломали Shizuku):

- `app/src/main/AndroidManifest.xml` — добавлен `<queries>`
- `app/src/main/java/ru/mcclicker/ShizukuBridge.kt` — имя пакета `moe.shizuku.privileged.api`
- `app/src/main/java/ru/mcclicker/ClickService.kt` — `SOURCE_MOUSE`
- `app/src/main/java/ru/mcclicker/OverlayService.kt` — кружок + прицел
- `app/src/main/java/ru/mcclicker/MainActivity.kt` — русский UI + CPS
- `app/build.gradle.kts` — `aidl = true` + Shizuku-зависимости

Удалить, если остались от старых версий:

- любые `AccessibilityService`-классы и их `<service>` в манифесте
- `res/xml/accessibility_service_config.xml`
