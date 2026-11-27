# YouTube Link Copier

Крошечное приложение-невидимка для Android 7.1 (API 25): получает ссылку через системное меню
«Поделиться», оставляет от неё только чистый рабочий URL YouTube и кладёт его в буфер обмена.
Своего интерфейса нет, иконки запуска нет, в фоне ничего не работает.

**Одно нажатие — одна чистая ссылка в буфере.**

## Что внутри

| Файл | Назначение |
|------|------------|
| `app/src/main/java/com/lemoncode/youtubelinkcopier/ShareActivity.java` | невидимая Activity-приёмник `ACTION_SEND`, копирование, Toast, `finish()` |
| `app/src/main/java/com/lemoncode/youtubelinkcopier/YouTubeUrlNormalizer.java` | поиск ссылки в тексте и нормализация URL (чистый Java, без android.*) |
| `app/src/test/java/com/lemoncode/youtubelinkcopier/YouTubeUrlNormalizerTest.java` | 32 unit-теста на все правила из ТЗ |
| `app/src/main/AndroidManifest.xml` | только `ACTION_SEND` + `text/plain`; ни `MAIN`, ни `LAUNCHER`; ни одного разрешения |
| `app/src/main/res/mipmap-*/ic_clipboard.png` | иконка буфера обмена (48…192 px) для меню «Поделиться» |
| `dist/YouTubeLinkCopier-1.0.apk` | готовый подписанный APK |

Требования к устройству: Android 7.1+ (minSdk 25). APK не содержит нативного кода,
поэтому одинаково работает на ARM64 (Kyocera DuraForce Pro E6810), ARM и x86.

## Установка

APK: `dist/YouTubeLinkCopier-1.0.apk` (подписан, ~45 КБ).

1. **С телефона:** скопировать APK на устройство, открыть файл, разрешить установку из этого
   источника, если система спросит, и нажать «Установить». Root/Magisk не нужны.
2. **Через ADB с компьютера:**
   ```bash
   adb install -r YouTubeLinkCopier-1.0.apk
   ```

После установки **иконки на рабочем столе и в списке приложений не появится** — так и задумано.
Приложение видно только в системном меню «Поделиться».

## Как пользоваться

1. Открыть любое видео / Shorts / плейлист / канал в YouTube.
2. Нажать «Поделиться».
3. Выбрать в списке **«Копировать ссылку»** (иконка буфера обмена).
4. Меню закроется, появится короткий Toast «✓ Ссылка скопирована», вы вернётесь в YouTube.
   При первом выборе Android спросит «ТОЛЬКО ОДИН РАЗ / ВСЕГДА» — если нажать «ВСЕГДА», меню
   вообще перестанет появляться: «Поделиться» → сразу копирование и возврат назад.
5. Вставить ссылку куда нужно — там будет только чистый URL.

Если в переданном тексте нет ссылки YouTube, буфер обмена не меняется, а появляется
Toast «Ссылка YouTube не найдена».

### Примеры преобразования

| Пришло | Скопировано |
|--------|-------------|
| `https://www.youtube.com/watch?v=ID&si=TRACKING` | `https://www.youtube.com/watch?v=ID` |
| `https://www.youtube.com/watch?v=ID&list=PL…&index=3&si=…` | `https://www.youtube.com/watch?v=ID` |
| `https://www.youtube.com/shorts/ID?si=…` | `https://www.youtube.com/shorts/ID` |
| `https://www.youtube.com/playlist?list=PL…&si=…` | `https://www.youtube.com/playlist?list=PL…` |
| `https://www.youtube.com/@handle/videos?si=…` | `https://www.youtube.com/@handle/videos` |
| `https://www.youtube.com/channel/UC…` | `https://www.youtube.com/channel/UC…` |
| `https://www.youtube.com/c/Name`, `/user/Name` | `https://www.youtube.com/c/Name`, `/user/Name` |
| `https://youtu.be/ID?si=…` | `https://www.youtube.com/watch?v=ID` |
| `https://youtu.be/ID?t=1m30s` | `https://www.youtube.com/watch?v=ID&t=1m30s` |
| `Название видео\nhttps://youtu.be/ID` | `https://www.youtube.com/watch?v=ID` |

Правила: протокол всегда `https`, домен всегда `www.youtube.com`, все параметры кроме
обязательных (`v`, `list` у плейлиста, `t`/`start`) отбрасываются; для каналов сохраняются
значимые разделы (`/videos`, `/shorts`, `/playlists`, `/streams`, …); ссылки на посторонние
домены и на имитации (`notyoutube.com`, `youtube.com.evil.tld`) не принимаются;
пунктуация, захваченная вместе со ссылкой (`)`, `.`, `»`), отбрасывается.

## Проверка работы

Установить и:
```bash
# 1) приложение не должно иметь точки запуска
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER com.lemoncode.youtubelinkcopier
# ожидается "No activity found"

# 2) приложение должно быть обработчиком текста
adb shell cmd package query-activities --brief -a android.intent.action.SEND -t text/plain | grep youtubelinkcopier

# 3) ручной прогон без YouTube
adb shell am start -a android.intent.action.SEND -t text/plain \
  --es android.intent.extra.TEXT "Rick Astley - Never Gonna Give You Up https://youtu.be/dQw4w9WgXcQ?si=tracking" \
  -n com.lemoncode.youtubelinkcopier/.ShareActivity
# ожидается Toast «✓ Ссылка скопирована» и возврат на предыдущий экран
```
На Android 7.1 буфер после этого можно посмотреть так:
`adb shell dumpsys clipboard` (на части прошивок содержимое скрыто — тогда просто вставьте
ссылку в любое поле ввода).

## Сборка из исходников

Нужны JDK 17 и Android SDK (platform 34, build-tools 34). Открыть папку проекта в Android Studio
или собрать из консоли:

```bash
./gradlew test            # unit-тесты нормализатора (32 шт.)
./gradlew assembleDebug   # installable debug APK: app/build/outputs/apk/debug/app-debug.apk
```

Release-сборка подписывается вашим ключом (в репозитории ключа нет):

```bash
keytool -genkeypair -keystore my.jks -alias linkcopier -keyalg RSA -keysize 2048 -validity 10000
./gradlew assembleRelease   # app/build/outputs/apk/release/app-release-unsigned.apk
zipalign -p -f 4 app-release-unsigned.apk aligned.apk
apksigner sign --ks my.jks --ks-key-alias linkcopier --out YouTubeLinkCopier.apk aligned.apk
```

> Готовый APK в `dist/` подписан временным личным ключом. Для обновления уже установленной копии
> собирайте новые версии своим ключом либо удалите приложение перед установкой другой подписи.

## Конфиденциальность и энергопотребление

- Нет разрешений вообще (в манифесте отсутствует блок `<uses-permission>`), в том числе нет
  `INTERNET`.
- Нет сервисов, приёмников (broadcast receivers), таймеров, слушателей и периодических задач:
  код запускается только когда пользователь выбрал пункт в «Поделиться».
- Ничего не логируется и никуда не отправляется; вся обработка — локальная, за миллисекунды.
- В буфер обмена попадает только нормализованный URL, без заголовка видео и прочего текста.

## Проверка работы

Проверено на эмуляторе Android 7.1.1 (API 25, google_apis x86_64) — та же система, что и на
Kyocera DuraForce Pro E6810, только архитектура другая (у APK нет нативного кода, поэтому
разницы нет).

| Что проверялось | Результат |
|---|---|
| `adb install` APK (подпись v2/v3, zipalign) | `Success` (Android 7.1 проверяет именно v2-подпись) |
| Пункт запуска в лаунчере | `No activity found` — иконки нет, как и требуется |
| Свежая установка → меню «Поделиться» | пункт **«Копировать ссылку»** с иконкой буфера, первым в списке |
| Реальное нажатие пункта в меню «Поделиться» | буфер = `https://www.youtube.com/watch?v=dQw4w9WgXcQ` (из текста с названием видео) |
| Видео + `list` + `index` + `si` | `https://www.youtube.com/watch?v=dQw4w9WgXcQ` |
| Shorts | `https://www.youtube.com/shorts/dQw4w9WgXcQ` |
| Плейлист | `https://www.youtube.com/playlist?list=PLabcdefghijklmnop` |
| Канал с разделом `/videos` | `https://www.youtube.com/@LinusTechTips/videos` |
| `youtu.be/ID?t=1m30s&si=…` | `https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=1m30s` |
| Чужая ссылка (`vimeo.com`, `notyoutube.com`) | буфер не изменился |
| Текст без ссылок | буфер не изменился |
| Toast | окно `Toast` с владельцем `com.lemoncode.youtubelinkcopier`; в пикселях видна зелёная галочка (#00C853), текст светлый |
| Список недавних задач | записи о приложении нет (`excludeFromRecents`) |
| Возврат назад | после `finish()` показывается предыдущий экран (в тесте — лаунчер / «Настройки») |
| Падения | в `logcat -b crash` пусто на всех сценариях |

Unit-тесты нормализатора: `./gradlew test` → 32 теста, 0 падений.

