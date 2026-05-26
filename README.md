# OTP Service

Учебный backend-проект — сервис для защиты операций с помощью одноразовых кодов подтверждения.

## Что делает сервис

Пользователь инициирует операцию, получает числовой OTP-код через один из четырёх каналов
(email, SMS, Telegram, файл), а затем подтверждает её, введя этот код. Администратор управляет
длиной кода и временем его жизни, а также может просматривать и удалять пользователей.

Просроченные коды помечаются фоновым процессом раз в 30 секунд.

## Стек

- **Java 17**, Spring Boot 3.2, Spring MVC
- **PostgreSQL 17** — хранилище пользователей, конфигурации и OTP-кодов
- **Spring Security + JJWT** — JWT-аутентификация, разграничение ролей ADMIN / USER
- **NamedParameterJdbcTemplate** — все запросы к БД вручную, без ORM
- **SLF4J + Logback** — логи в консоль и в `logs/otp-service.log`
- **Maven**

## Быстрый старт через Docker

Требуется Docker с плагином Compose.

```bash
make up       # поднимает PostgreSQL, MailHog, SMPP-симулятор и само приложение
```

Приложение будет доступно на `http://localhost:8080`.  
Веб-интерфейс MailHog для просмотра отправленных писем: `http://localhost:8025`.

```bash
make down     # остановить всё
make clean    # остановить + удалить тома и папку target
```

## Тестирование

Интеграционные тесты поднимают все контейнеры, прогоняют запросы к каждому эндпоинту
и проверяют ответы. Тестируются каналы FILE и EMAIL; SMS и Telegram требуют живых внешних
сервисов, поэтому в автотестах не проверяются.

```bash
make test        # поднять контейнеры → прогнать тесты → остановить контейнеры
make test-keep   # то же, но оставить контейнеры запущенными после теста
```

Пример вывода при успехе:

```
▸ Регистрация
  ✓ Регистрация администратора (HTTP 200)
  ✓ Запрет второго администратора (HTTP 400)
  ...
▸ OTP: канал EMAIL
  ✓ Генерация OTP (EMAIL) (HTTP 200)
  ✓ OTP-код из MailHog прочитан: 987448
  ✓ Валидация верного кода (EMAIL) (HTTP 200)

──────────────────────────────────────────
  Тестов:  30
  Прошло:  30
  Упало:   0
```

## Запуск локально (без Docker)

Нужен PostgreSQL 17 на `localhost:5432`. Создать базу:

```sql
CREATE DATABASE otpdb;
CREATE USER otp WITH PASSWORD 'otp';
GRANT ALL ON DATABASE otpdb TO otp;
```

Схема создаётся автоматически при первом старте (`schema.sql`).

```bash
make run      # mvn spring-boot:run
```

## Конфигурация

Все настройки в `src/main/resources/application.yml`. При запуске в Docker их можно
переопределить через переменные окружения:

| Переменная                    | По умолчанию                              |
|-------------------------------|-------------------------------------------|
| `SPRING_DATASOURCE_URL`       | `jdbc:postgresql://localhost:5432/otpdb`  |
| `SPRING_MAIL_HOST`            | `localhost`                               |
| `SPRING_MAIL_PORT`            | `1025`                                    |
| `APP_SMPP_HOST`               | `localhost`                               |
| `APP_SMPP_PORT`               | `2775`                                    |
| `APP_JWT_SECRET`              | base64-строка в application.yml           |
| `APP_JWT_EXPIRATION_MS`       | `3600000` (1 час)                         |
| `APP_TELEGRAM_BOT_TOKEN`      | —                                         |

## API

### Аутентификация (публичный доступ)

```
POST /auth/register   { "login": "...", "password": "...", "role": "USER" | "ADMIN" }
POST /auth/login      { "login": "...", "password": "..." }  → { "token": "..." }
```

Второй администратор зарегистрировать не получится — сервис вернёт ошибку.

### Администратор (`Authorization: Bearer <token>`, роль ADMIN)

```
GET    /admin/users           — список всех пользователей (без администраторов)
DELETE /admin/users/{id}      — удалить пользователя и все его OTP-коды
GET    /admin/config          — текущая конфигурация кодов
PUT    /admin/config          { "codeLength": 6, "ttlSeconds": 300 }
```

### Пользователь (`Authorization: Bearer <token>`, роль USER)

```
POST /otp/generate   { "operationId": "op-123", "channel": "EMAIL", "destination": "user@mail.com" }
POST /otp/validate   { "operationId": "op-123", "code": "748291" }
```

Доступные каналы: `EMAIL`, `SMS`, `TELEGRAM`, `FILE`.  
Для `FILE` поле `destination` не нужно — код записывается в `otp_codes.txt` в корне проекта.  
Для `TELEGRAM` в `destination` передаётся числовой chat ID пользователя.

## Внешние зависимости

**MailHog** — эмулятор SMTP-сервера. В docker-compose поднимается автоматически.  
Для реальной отправки писем поменяйте `spring.mail.*` на настройки вашего SMTP.

**SMPP-симулятор** — эмулятор для тестирования SMS. Поднимается в docker-compose.  
Настройки в блоке `app.smpp` в `application.yml`.

**Telegram** — создайте бота через @BotFather, пропишите токен в `APP_TELEGRAM_BOT_TOKEN`.
Отдельный контейнер не нужен — приложение обращается к `api.telegram.org` напрямую.

### Настройка Telegram-бота

1. Создать бота через [@BotFather](https://t.me/BotFather), скопировать токен в `application.yml`.
2. Написать своему боту любое сообщение в Telegram (иначе `getUpdates` вернёт пустой список).
3. Узнать свой `chat_id`:
   ```bash
   curl -s "https://api.telegram.org/bot<TOKEN>/getUpdates" | python3 -m json.tool
   ```
   В ответе найдите `"chat": {"id": 123456789, ...}` — это и есть ваш chat_id.

### Сценарий: отправить OTP через Telegram и подтвердить его

```bash
# 1. Зарегистрироваться
curl -s -X POST http://localhost:8080/auth/register \
  -H "Content-Type: application/json" \
  -d '{"login":"alice","password":"secret123","role":"USER"}'

# 2. Войти и получить токен
TOKEN=$(curl -s -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"login":"alice","password":"secret123"}' \
  | python3 -c "import sys,json; print(json.load(sys.stdin)['token'])")

# 3. Отправить OTP на Telegram (подставьте свой chat_id)
curl -s -X POST http://localhost:8080/otp/generate \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{
    "operationId": "my-operation-01",
    "channel": "TELEGRAM",
    "destination": "<ваш_chat_id>"
  }'

# 4. Ввести код из Telegram-сообщения
curl -s -X POST http://localhost:8080/otp/validate \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{
    "operationId": "my-operation-01",
    "code": "<код из бота>"
  }'
```

При успехе последний запрос вернёт `{"message": "Code is valid"}`.

## Структура проекта

```
src/main/java/com/example/otp/
├── controller/      — HTTP-обработчики (AuthController, AdminController, OtpController)
├── service/         — бизнес-логика
│   └── sender/      — отправка OTP: Email, Sms, Telegram, File
├── dao/             — запросы к БД через JDBC
├── model/           — сущности и DTO
├── security/        — JWT-фильтр и конфигурация Spring Security
├── scheduler/       — фоновая пометка просроченных кодов
└── logging/         — фильтр логирования HTTP-запросов
```

## Статусы OTP-кода

| Статус    | Когда выставляется                                     |
|-----------|--------------------------------------------------------|
| `ACTIVE`  | сразу после генерации                                  |
| `USED`    | после успешной валидации                               |
| `EXPIRED` | планировщик отметил как просроченный (раз в 30 сек)   |
