# Kazik client

Клиент на Kotlin Multiplatform + Compose Multiplatform для Android и iOS. Сценарии — в [../USE_CASES.md](../USE_CASES.md).

## 1. Backend

```bash
cd server
cp .env.example .env
docker compose up -d --build --wait
```

Без ключа Z-банка — с заглушкой банка:

```bash
docker compose -f docker-compose.yml -f docker-compose.e2e.yml up -d --build --wait
```

Тестовый аккаунт: пользователь `player`, пароль — `KAZIK_DEMO_PASSWORD` из `.env`. Либо зарегистрируйтесь в приложении.
Тестовые карты настоящего Z-банка выдаёт его автор; для заглушки подходят любые 16 цифр (`4000000000000069` — «не хватает денег»).

Клиент ходит на порт 8081 (API) и 8080 (Keycloak) одного адреса. Адрес по умолчанию задан в `Platform.android.kt` и `MainViewController.kt` в `composeApp`, для Android его можно поменять при сборке свойством `kazik.host`.

VPN на компьютере выключать не нужно: в локальном realm требование HTTPS отключено. Аккаунты, зарегистрированные в приложении, пропадают при пересоздании контейнера Keycloak.

## 2. Android

Нужны JDK 21 и Android SDK. Путь к SDK — в переменной `ANDROID_HOME` или в `local.properties` (`sdk.dir=...`).

```bash
cd client
./gradlew :androidApp:installDebug
```

Или открыть папку `client/` в Android Studio / IntelliJ IDEA и запустить `androidApp`.

- **Эмулятор:** приложение само использует `10.0.2.2`.
- **Телефон по USB:** приложение использует `localhost`, выполните команды ниже.

```bash
adb reverse tcp:8080 tcp:8080
```

```bash
adb reverse tcp:8081 tcp:8081
```

- **Телефон без кабеля:** соберите приложение с адресом backend. Это IP компьютера, если телефон в той же Wi-Fi сети, или адрес сервера, где запущен backend.

```bash
./gradlew :androidApp:assembleDebug -Pkazik.host=192.168.1.10
```

## 3. iOS (только macOS с Xcode)

Откройте `client/iosApp/iosApp.xcodeproj` в Xcode, выберите симулятор и нажмите Run. Gradle соберёт общий фреймворк сам.

- **Симулятор:** адрес `localhost`.
- **iPhone:** впишите `TEAM_ID` в `iosApp/Configuration/Config.xcconfig`, а в `MainViewController.kt` замените `localhost` на IP компьютера в локальной сети.

## Тесты общего кода

```bash
cd client
./gradlew ktlintCheck :composeApp:testAndroidHostTest
```

`ClientTest` проверяет разбор ошибок, обновление токена и хранение ключей, `ViewModelTest` — состояния экранов: двойное нажатие, неизвестный исход спина и оплаты, ожидание зачисления.

## Устройство

```
composeApp/src/
  commonMain/  business        модели по областям (games, wallet, payments, rewards),
                               services (XxxService + XxxServiceImpl), exceptions, деньги, проверка форм
               infrastructure  KazikApi (Ktor), DTO/request и DTO/response, repository (сессия, незавершённые операции)
               presentation    ViewModel и экраны (Compose), навигация
               composeResources  картинки символов барабана
  androidMain/ SharedPreferences, движок OkHttp, звуки (SoundPool)
  iosMain/     NSUserDefaults, движок Darwin, звуки (AVAudioPlayer), точка входа
androidApp/    MainActivity, KazikApplication (держит AppContainer)
iosApp/        SwiftUI-обёртка
```

**Что в commonMain и почему.** Всё, что не зависит от платформы: правила форм, работа с сервером, состояние экранов и сам интерфейс. Сценарии на Android и iOS одинаковые, и писать их дважды незачем. В `androidMain` и `iosMain` остались только хранилище строк, адрес сервера по умолчанию, HTTP-движок и точка входа.

**Архитектура — MVVM и слои.** Экран подписан на `StateFlow` из ViewModel и вызывает её методы. ViewModel знает только интерфейсы сервисов (`GameService`, `PaymentService` и т. д.), сервис ходит в `KazikApi` и репозитории. Зависимости собирает `AppContainer`.

**Путь одного действия (спин):** кнопка → `SpinViewModel.requestSpin()` (проверка ставки, подтверждение) → `GameServiceImpl.spin()` сохраняет ключ в `PendingOperationRepository` → `KazikApi.spin()` → `POST /api/v1/games/slots/{code}/spins` с `Idempotency-Key` → ответ → новое `SpinState` → Compose докручивает барабаны и показывает баланс.

**Ошибки и повторы.**

- Кнопка выключается на время запроса, а ViewModel проверяет флаг до запуска корутины.
- Изменяющие запросы сами не повторяются. Если ответ неизвестен (таймаут, обрыв, 5xx), ключ остаётся на диске, и пользователь повторяет **тот же** запрос.
- Отказ сервера (4xx) окончателен: ключ удаляется, форма остаётся заполненной.
- Единственный автоматический повтор — после 401 с обновлением токена: такой запрос сервер не выполнял.

**Настройки.** Тема (как в системе, светлая, тёмная), язык, звук и картинка профиля хранятся в `SettingsRepository`. Переводы лежат рядом с местом показа: `tr("Войти", "Log in")` из `business/Translation.kt`. Фон крутки в разных темах — `spin/Arcade.kt`.

**Пересоздание Activity.** ViewModel переживает поворот экрана, поэтому формы и идущий запрос не теряются. Если процесс убит, сессия и незавершённые операции читаются из хранилища, данные карты не сохраняются.

**Ограничения.** Для локального запуска Keycloak принимает http с любого адреса (`sslRequired: none`), на настоящем сервере так делать нельзя. Токены лежат в обычном хранилище приложения (не Keystore/Keychain). Связь по http без TLS — только для локального и учебного сервера.

## Звуки

Четыре файла в `composeResources/files` синтезированы скриптом, чужих записей нет.

## Картинки

Символы барабана и картинки-призы взяты с Pinterest для учебной работы. Авторы и лицензии не проверялись, поэтому перед любой публикацией их нужно заменить.

| Что | Источник |
|---|---|
| Вишня, алмаз, колокольчик, семёрка | https://i.pinimg.com/736x/41/97/50/419750c9019562412cacb30903b09066.jpg |
| Лимон | https://i.pinimg.com/736x/29/20/fd/2920fdbd3201930026ec315de0e4c8e7.jpg |
| Капибара с клубникой | https://i.pinimg.com/736x/f9/44/3f/f9443fa3a04114134d5d5b3864b2c960.jpg |
| Капибара в очках | https://i.pinimg.com/736x/2e/5b/94/2e5b94a64ee6f161583c15ce67f02bc6.jpg |
| С деньгами и монетами | https://i.pinimg.com/736x/4a/dd/b2/4addb2e0d176bbd71d80a699e9ae0fee.jpg |
| С тюльпаном | https://i.pinimg.com/736x/e7/10/2e/e7102e890d6e2f98834d593583a83122.jpg |
| Спящая | https://i.pinimg.com/736x/ed/90/46/ed90462c698aeefe8dc32af2f913ab21.jpg |
| С листиком | https://i.pinimg.com/736x/b7/a0/02/b7a0027b3487a60a7a56d46b1ff2ccca.jpg |
| С сердечками | https://i.pinimg.com/736x/8e/5d/a8/8e5da897b1dc6c341f3f92a01b0a4061.jpg |
| С мячом | https://i.pinimg.com/736x/a7/df/59/a7df596c21be054e8e42add911c214bd.jpg |
| Призы `server/prizes/common-1..5.jpg` | https://i.pinimg.com/736x/b7/a0/02/b7a0027b3487a60a7a56d46b1ff2ccca.jpg, https://i.pinimg.com/736x/2e/5b/94/2e5b94a64ee6f161583c15ce67f02bc6.jpg, https://i.pinimg.com/736x/8e/5d/a8/8e5da897b1dc6c341f3f92a01b0a4061.jpg, https://i.pinimg.com/736x/ed/90/46/ed90462c698aeefe8dc32af2f913ab21.jpg, https://i.pinimg.com/736x/e7/10/2e/e7102e890d6e2f98834d593583a83122.jpg |

Редкость приза задаётся началом имени файла в `server/prizes`: `common-*`, `rare-*` (1 из 100), `epic-*` (1 из 1 000), `secret-*` (1 из 10 000). Файлы без такого начала не выпадают, пока в папке есть хотя бы один с ним.

Папка `server/prizes` (кроме `sample-*.svg`) не попадает в git: на другой компьютер призы нужно скопировать вручную.
