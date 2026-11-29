# MC Mouse Clicker

Автокликер для Minecraft Bedrock на Android. Кликает **левой кнопкой мыши** через Shizuku
(`injectInputEvent`, `SOURCE_MOUSE`), а не через `AccessibilityService.dispatchGesture` —
поэтому управление в игре (джойстик, прыжок) не рвётся.

## Что внутри

- Плавающий круглый кружок поверх игры, перетаскивается.
- Тап по кружку — старт/стоп кликов.
- Голубой прицел — точка, куда уходят клики. Перетаскивается, пока клики выключены.
- CPS 10–50 ползунком.
- Интерфейс на русском.
- Если Shizuku-канал не поднялся — **явная ошибка**, никакого тихого отката на касания.

## Структура (минимум файлов)

```
mc-mouse-clicker/
├─ settings.gradle.kts
├─ build.gradle.kts
├─ gradle.properties
├─ .github/workflows/build.yml
└─ app/
   ├─ build.gradle.kts
   ├─ proguard-rules.pro
   └─ src/main/
      ├─ AndroidManifest.xml
      ├─ aidl/ru/mcclicker/IClickService.aidl
      ├─ res/values/strings.xml
      └─ java/ru/mcclicker/
         ├─ MainActivity.kt      — экран настроек
         ├─ OverlayService.kt    — кружок + цикл кликов
         ├─ ShizukuBridge.kt     — вся логика Shizuku
         └─ ClickService.kt      — инъекция ЛКМ (uid 2000)
```

## Сборка APK

### Вариант 1 — GitHub Actions (без ПК)

1. Создайте пустой репозиторий на GitHub.
2. Залейте файлы (см. `FILES.md`).
3. Вкладка **Actions** → workflow **Build APK** запустится сам.
4. Через 3–6 минут → **Artifacts** → `mc-mouse-clicker-debug` → скачать, распаковать, внутри `app-debug.apk`.

### Вариант 2 — локально

```bash
gradle assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Включение

1. Установить APK (разрешить установку из неизвестных источников).
2. **Разрешение на оверлей:** приложение само откроет нужный экран при нажатии «Показать кружок».
3. **Shizuku:** открыть Shizuku → «Запустить» (через отладку по Wi-Fi или ADB).
4. В приложении нажать **«Подключить Shizuku»** → в диалоге **«Разрешить всегда»**.
5. Дождаться зелёного **«Shizuku: готов ✓»**.
6. Выставить CPS ползунком.
7. **«Показать кружок»** → открыть Minecraft.
8. Перетащить кружок в удобное место, тапнуть — пошли клики. Ещё тап — стоп.

## Если не работает

| Симптом | Причина | Что делать |
|---|---|---|
| «Shizuku: не установлен» | пакет не виден | проверить, что стоит `moe.shizuku.privileged.api` |
| «Shizuku: не запущен» | сервис упал | открыть Shizuku → «Запустить» |
| «Shizuku: ошибка» + текст | bindUserService упал | включить автозапуск приложения в настройках прошивки |
| Клики идут, но игра не реагирует | игра не принимает мышь | см. ниже |
| Управление рвётся | канал не поднялся | проверить статус, не запускать без «готов ✓» |

## Важно про мышь в Minecraft

Minecraft Bedrock на Android **не всегда** принимает инъектированные события мыши как клики
по блокам — зависит от версии и от того, включён ли в игре режим мыши.
Если клики не срабатывают, но управление не рвётся — значит инъекция работает,
а игра просто игнорирует `SOURCE_MOUSE`. В этом случае в `ClickService.kt`
замените `InputDevice.SOURCE_MOUSE` на `InputDevice.SOURCE_TOUCHSCREEN`
и `TOOL_TYPE_MOUSE` на `TOOL_TYPE_FINGER` — останется тот же `injectInputEvent`,
управление по-прежнему не рвётся.

## Лицензия

MIT
