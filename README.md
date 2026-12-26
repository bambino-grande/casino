# Kazik

Казино на внутриигровой валюте **наеБАЛЛЫ**: пополнение картой через Z-банк, слоты с джекпотом и картинкой-призом, донаты по СБП.

Лабораторная работа №4: к серверу из прошлых лаб добавлено приложение для Android и iOS.

- [client/](client/README.md) — приложение на Kotlin Multiplatform и Compose Multiplatform: запуск, устройство, тесты.
- `server/` — микросервисы: наружу REST, между сервисами gRPC и Kafka. Описаны ниже.
- [USE_CASES.md](USE_CASES.md) — сценарии.
- `screens/` — скриншоты: в `android/` все экраны, в `ios/` основные (интерфейс на обеих платформах общий).

## Запуск сервера

```bash
cd server
cp .env.example .env
docker compose up -d --build
```

- Swagger всех сервисов: http://localhost:8081/swagger-ui.html. Вход через **Authorize**, пользователи `player` и `admin`, пароль — `KAZIK_DEMO_PASSWORD` из `.env`.
- Keycloak: http://localhost:8080.

## Архитектура

| Сервис | REST | gRPC | Что делает |
|---|---|---|---|
| identity-service | 8091 | — | регистрация в Keycloak, общий Swagger |
| wallet-service | 8092 | 9192 | леджер наеБАЛЛОВ |
| payments-service | 8093 | — | Z-банк, СБП, донаты |
| games-service | 8094 | клиент wallet и rewards | слоты, лобби |
| rewards-service | 8095 | 9195 | картинки-призы |

- Клиенты ходят через шлюз nginx на `:8081`.
- У каждого сервиса своя база (`kazik_wallet`, `kazik_payments`, …).
- Контракты (proto-файлы и события Kafka) лежат в модуле `contracts`, общий код — в `common`.

Как устроены основные сценарии:

- **Спин** — синхронная сага по gRPC. Раунд проходит статусы `PENDING → BET_PLACED → COMPLETED` (или `REJECTED`). Вызовы кошелька идемпотентны по `round:<id>:bet` и `round:<id>:win`.
- **Пополнение** — `PaymentSucceeded` записывается в outbox и через Kafka доходит до wallet.
- **Сверка с банком** — если ответ банка потерян, `PaymentReconciliationService` ищет списание в выписке Z-банка (`GET /api/partner/entries`) и доводит платёж до конца.
- **Автоматы** — правила каждого вида автомата лежат в своём классе: `LineRules`, `GridRules`, `FiveReelRules`, `RespinRules` (интерфейс `SlotRules`).
- **Джекпот** — `JackpotWon` записывается в outbox и через Kafka доходит до rewards. Спин не ждёт выдачи приза.

**Корутины:**

- спин и лобби — suspend-обработчики;
- лобби опрашивает wallet и rewards параллельно (`async` с отдельным таймаутом на каждый вызов);
- outbox отправляет события в Kafka параллельно;
- застрявшие раунды восстанавливаются параллельно, с ограничением через `Semaphore`.

## Обработка ошибок

| Ситуация | Поведение |
|---|---|
| Таймаут | deadline на каждую попытку gRPC и общий `withTimeout` на все попытки; read-timeout у Z-банка |
| Retry | gRPC: на `UNAVAILABLE` и `DEADLINE_EXCEEDED`, backoff с jitter. Z-банк: на 5xx, с тем же `Idempotency-Key`. Kafka-consumer: backoff, затем DLT |
| Ответ банка потерян | повтор клиента с тем же ключом, иначе сверка с выпиской раз в минуту. Платёж засчитывается, только если сумма совпала, время отличается не больше чем на 2 минуты и подходит ровно одна запись. Иначе в лог пишется ошибка, и платёж разбирают вручную: ключа операции в выписке нет |
| Нет картинок-призов | после повторов событие уходит в `<topic>.dlt`; когда картинки появятся, его нужно отправить заново, приз выдастся один раз |
| Сервис недоступен | спин → 503, раунд доводится повтором или `RoundRecoveryWorker` без двойного списания; лобби отдаёт `unavailable: [...]`; если лежит Kafka, событие ждёт в outbox; шлюз → 503 |
| Ошибка от сервиса | `ALREADY_EXISTS` → 409, `INTERNAL` → 503; нехватка средств — это ответ (`oneof`), а не ошибка → 422 |
| Повтор или битое событие | inbox и бизнес-ключи; битое событие сразу уходит в `<topic>.dlt` |

## Docker

- У каждого сервиса свой multi-stage Dockerfile: сборка на JDK, запуск на `21-jre-alpine` со слоями Spring Boot, не от root.
- Graceful shutdown:
  - `server.shutdown=graceful`;
  - gRPC-сервер и фоновые воркеры останавливаются через `SmartLifecycle`;
  - в compose задан `stop_grace_period`.

## Запуск на сервере

`server/docker-compose.server.yml` ограничивает память сервисов. База и Kafka опубликованы только на `127.0.0.1`, наружу открыты порты 8080 и 8081. Банк берётся из `.env`.

```bash
docker compose -f docker-compose.yml -f docker-compose.server.yml up -d --wait
```

Чтобы вместо настоящего банка работала заглушка, добавьте `-f docker-compose.e2e.yml`.

На сервере с 2 ГБ памяти нужен swap, а образы сервисов лучше собрать на компьютере (`docker buildx build --platform linux/amd64`) и перенести через `docker save` и `docker load`. Клиент для сервера собирается с его адресом: `./gradlew :androidApp:assembleDebug -Pkazik.host=<адрес>`. Связь идёт по http, поэтому это только учебный стенд.

## Тесты

```bash
cd server
./gradlew ktlintCheck test integrationTest
```

- `test` — бизнес-логика.
- `integrationTest` — каждый сервис с Postgres и Kafka в Testcontainers; Z-банк, Keycloak и соседние gRPC-сервисы заменены фейками.

Сквозной сценарий по всем сервисам (Z-банк заменён WireMock):

```bash
docker compose -f docker-compose.yml -f docker-compose.e2e.yml up -d --build --wait
./gradlew :e2e-tests:e2eTest
```

Шаги сценария:

1. Регистрация и пополнение.
2. Баланс приходит через Kafka.
3. Спин и его повтор.
4. Отказ карты.
5. Кошелёк останавливается → спин получает 503 → кошелёк запускается → тот же ключ доводит раунд.
