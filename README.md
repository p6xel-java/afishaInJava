<div align="center">

# Afisha

**Платформа поиска мероприятий и покупки электронных билетов**

![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.1-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED)
![API](https://img.shields.io/badge/API-REST-blue)

[Возможности](#возможности) · [Архитектура](#архитектура) · [Запуск](#быстрый-старт) · [REST API](#rest-api) · [Безопасность](#безопасность)

</div>

## О проекте

Afisha — учебное full-stack веб-приложение на Java для просмотра мероприятий, управления личным кабинетом и покупки электронных билетов. Каталог пополняется через Timepad API, платежи обрабатываются через ЮKassa, а оплаченные билеты доступны по индивидуальной ссылке с QR-кодом и отправляются по электронной почте.

Backend предоставляет REST API. Frontend на HTML, CSS и Vanilla JavaScript (создан с помощью ИИ) обслуживается самим Spring Boot; отдельный Node.js-сервер не требуется.

## Возможности

| Пользователь | Администратор |
| --- | --- |
| Просмотр, поиск и сортировка мероприятий | Создание мероприятий |
| Регистрация, вход, обновление сессии и выход | Импорт уникальных мероприятий из Timepad |
| Редактирование профиля, email и пароля | Запуск синхронизации каталога |
| Покупка билетов через ЮKassa | |
| Просмотр собственных билетов | |
| Получение электронного билета с QR-кодом | |

При запуске приложение пытается импортировать 100 новых мероприятий Санкт-Петербурга. Фактическое количество зависит от доступных данных Timepad. Ошибки импорта записываются в журнал.

## Технологии

| Компонент | Стек |
| --- | --- |
| Backend | Java 17, Spring Boot 4.1.1, Spring MVC, Bean Validation |
| Безопасность | Spring Security, JJWT 0.12.5, BCrypt, refresh tokens |
| Данные | PostgreSQL 16, Spring Data JPA, Hibernate |
| Интеграции | Timepad API, ЮKassa REST API |
| Почта и билеты | Spring Mail, Mailpit, ZXing 3.5.4 |
| Frontend | HTML, CSS, Vanilla JavaScript |
| Документация | springdoc-openapi 3.2.0, Swagger UI |
| Инфраструктура | Docker, Docker Compose, ngrok |
| Сборка и тесты | Maven Wrapper, JUnit, Mockito, Lombok |

## Архитектура

```mermaid
flowchart LR
    Browser[Веб-браузер] --> API[Spring Boot REST API]
    API --> Security[Spring Security / JWT]
    API --> Services[Сервисный слой]
    Services --> JPA[Spring Data JPA]
    JPA --> DB[(PostgreSQL)]
    Services --> Timepad[Timepad API]
    Services --> Pay[ЮKassa API]
    Pay -->|Webhook через публичный URL| API
    Services --> QR[ZXing]
    Services --> Mail[SMTP / Mailpit]
```

Основные сущности: `User`, `Event`, `Ticket`, `RefreshToken`. Контроллеры принимают HTTP-запросы, сервисы реализуют бизнес-логику, репозитории обеспечивают доступ к данным, DTO отделяют API от JPA-сущностей.

## Быстрый старт

Потребуются Git, Docker и Docker Compose. Для импорта нужен токен Timepad, для тестовой оплаты — реквизиты тестового магазина ЮKassa. Для webhook из интернета потребуется публичный HTTPS-адрес (например, ngrok).

### 1. Клонирование

```bash
git clone https://github.com/p6xel-java/afishaInJava.git
cd afishaInJava
```

### 2. Исправление текущей конфигурации

> В текущей версии репозитория свойства ЮKassa в `src/main/resources/application.properties` содержат некорректные placeholders. Перед запуском замените эти две строки:

```properties
yookassa.shop-id=${YOOKASSA_SHOP_ID}
yookassa.secret-key=${YOOKASSA_SECRET_KEY}
```

В секцию `services.app.environment` файла `compose.yaml` добавьте передачу следующих переменных (пока она отсутствует):

```yaml
APP_BASE_URL: ${APP_BASE_URL:-http://localhost:8080}
APP_ORIGIN: ${APP_ORIGIN:-http://localhost:8080}
REFRESH_COOKIE_SECURE: ${REFRESH_COOKIE_SECURE:-true}
```

### 3. Переменные окружения

Создайте `.env` в корне проекта. Не используйте опубликованные значения из старого `.env.example` — создайте собственные секреты.

```dotenv
JWT_SECRET=<your-random-secret-at-least-32-bytes>
TIMEPAD_API_TOKEN=<your-timepad-token>
YOOKASSA_SHOP_ID=<your-test-shop-id>
YOOKASSA_SECRET_KEY=<your-test-secret-key>
APP_BASE_URL=http://localhost:8080
APP_ORIGIN=http://localhost:8080
REFRESH_COOKIE_SECURE=false
```

Сгенерировать случайный JWT-секрет можно командой `openssl rand -hex 32`.

| Переменная | Назначение |
| --- | --- |
| `JWT_SECRET` | Ключ подписи JWT |
| `TIMEPAD_API_TOKEN` | Авторизация в Timepad API |
| `YOOKASSA_SHOP_ID`, `YOOKASSA_SECRET_KEY` | Реквизиты магазина после исправления конфигурации |
| `APP_BASE_URL` | Базовый URL для ссылок приложения |
| `APP_ORIGIN` | Разрешённый Origin для refresh/logout |
| `REFRESH_COOKIE_SECURE` | `false` только для локальной HTTP-разработки; `true` для HTTPS |
| `NGROK_AUTHTOKEN`, `NGROK_DOMAIN` | Настройки публичного туннеля (при использовании ngrok) |
| `SPRING_DATASOURCE_*`, `SPRING_MAIL_*` | Переопределение подключения к БД и SMTP |

### 4. Локальный запуск без ngrok

```bash
docker compose up --build -d db mailpit app
docker compose ps
docker compose logs -f app
```

| Сервис | Адрес |
| --- | --- |
| Веб-приложение | http://localhost:8080 |
| Личный кабинет | http://localhost:8080/me.html |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Mailpit | http://localhost:8025 |
| PostgreSQL | localhost:5432 |

Mailpit перехватывает тестовые письма и не доставляет их на реальные адреса. Без публичного webhook полный цикл подтверждения платежа ЮKassa из интернета недоступен.

### 5. Запуск с публичным HTTPS-адресом

Добавьте в `.env`:

```dotenv
NGROK_AUTHTOKEN=<your-ngrok-authtoken>
NGROK_DOMAIN=<your-reserved-domain.ngrok-free.app>
APP_BASE_URL=https://<your-reserved-domain.ngrok-free.app>
APP_ORIGIN=https://<your-reserved-domain.ngrok-free.app>
REFRESH_COOKIE_SECURE=true
```

Замените предыдущие значения `APP_BASE_URL`, `APP_ORIGIN`, `REFRESH_COOKIE_SECURE`, не дублируйте их. После этого:

```bash
docker compose up --build -d
```

Открывайте приложение через настроенный HTTPS-адрес. Инспектор ngrok доступен по адресу http://localhost:4041. В настройках уведомлений тестового магазина ЮKassa укажите `https://<your-domain>/api/v1/payments/webhook` и событие `payment.succeeded`.

Остановка: `docker compose down`. Данные сохраняются в volume `postgres_data`; команда `docker compose down -v` удаляет и данные БД.

## REST API

Базовый путь — `/api/v1`. Схемы DTO и ответы доступны в Swagger UI после запуска приложения.

| Метод | Маршрут | Назначение | Доступ |
| --- | --- | --- | --- |
| POST | `/auth/register` | Регистрация | Публичный |
| POST | `/auth/login` | Получение access token и refresh cookie | Публичный |
| POST | `/auth/refresh` | Обновление пары токенов | Refresh cookie |
| POST | `/auth/logout` | Отзыв refresh token | Refresh cookie |
| GET | `/users/me` | Профиль | JWT |
| PATCH | `/users/me` | Изменение профиля | JWT |
| PATCH | `/users/me/email` | Изменение email | JWT |
| PATCH | `/users/me/password` | Изменение пароля | JWT |
| GET | `/events` | Каталог | Публичный |
| GET | `/events/{id}` | Детали мероприятия | Публичный |
| POST | `/events` | Создание мероприятия | ADMIN |
| POST | `/events/import` | Импорт из Timepad | ADMIN |
| POST | `/events/sync` | Синхронизация (скрыт в Swagger) | ADMIN |
| POST | `/payments/intent` | Создание платежа | JWT |
| POST | `/payments/webhook` | Уведомление ЮKassa | Публичный URL |
| GET | `/tickets/me` | Собственные билеты | JWT |
| GET | `/tickets/{token}` | Оплаченный билет по токену | По токену |

### Примеры запросов

Регистрация:

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"user@example.com","password":"strongPassword123","firstName":"Иван","lastName":"Иванов"}'
```

Вход с сохранением refresh cookie:

```bash
curl -c cookies.txt -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"user@example.com","password":"strongPassword123"}'
```

Для защищённых запросов передайте access token из ответа:

```bash
curl http://localhost:8080/api/v1/tickets/me \
  -H 'Authorization: Bearer <ACCESS_TOKEN>'
```

Обновление токенов (локальная HTTP-конфигурация):

```bash
curl -b cookies.txt -c cookies.txt -X POST http://localhost:8080/api/v1/auth/refresh \
  -H 'X-Requested-With: XMLHttpRequest' \
  -H 'Origin: http://localhost:8080'
```

Для logout используйте аналогичный запрос к `/api/v1/auth/logout`. Файл cookies.txt содержит чувствительные данные, не публикуйте его.

Импорт мероприятий администратором:

```bash
curl -X POST 'http://localhost:8080/api/v1/events/import?count=100' \
  -H 'Authorization: Bearer <ADMIN_ACCESS_TOKEN>'
```

Параметры: `location` (по умолчанию Санкт-Петербург), `count` (1–1000, по умолчанию 100). Ответ содержит `requestedCount`, `importedCount`, `targetReached`. Публичная регистрация не предназначена для выдачи роли ADMIN.

## Аутентификация

- Access token — JWT со сроком действия 10 минут.
- Refresh token — случайный токен со сроком действия 7 дней; в БД хранится SHA-256-хеш.
- Refresh cookie: `HttpOnly`, `SameSite=Strict`, путь `/api/v1/auth`, `Secure` настраивается.
- При refresh старый токен отзывается, выдаётся новая пара токенов. Повторное использование отозванного refresh token приводит к отзыву refresh-токенов пользователя.
- Refresh и logout проверяют `X-Requested-With`, а при наличии — `Origin` и `Sec-Fetch-Site`.
- Logout отзывает refresh token; уже выданный access token может оставаться действительным до истечения срока.

## Покупка билета

```mermaid
sequenceDiagram
    actor U as Пользователь
    participant A as Afisha
    participant P as ЮKassa
    participant D as PostgreSQL
    participant M as SMTP
    U->>A: POST /payments/intent (JWT)
    A->>P: Создание платежа
    P-->>A: URL оплаты
    A-->>U: URL оплаты
    U->>P: Оплата
    P->>A: payment.succeeded webhook
    A->>P: Проверка платежа
    A->>D: Билет PAID
    A->>M: Отправка билета с QR-кодом
    U->>A: GET /tickets/{token}
```

Возврат с платёжной страницы сам по себе не подтверждает оплату. Билет доступен после серверной проверки уведомления. QR-код содержит ссылку на `ticket.html?token=...`; в БД хранится хеш токена билета. Импортированные мероприятия без подходящей цены или даты могут быть недоступны для покупки.

## Структура проекта

```text
.
├── compose.yaml
├── Dockerfile
├── pom.xml
├── .env.example
├── mvnw / mvnw.cmd
└── src/
    ├── main/
    │   ├── java/com/example/afisha/
    │   │   ├── config/       # Spring, Security, импорт при запуске
    │   │   ├── controller/   # REST API
    │   │   ├── dto/          # Запросы и ответы
    │   │   ├── entity/       # JPA-сущности
    │   │   ├── exception/    # Обработка ошибок
    │   │   ├── repository/   # Доступ к БД
    │   │   ├── security/     # JWT и аутентификация
    │   │   └── service/      # Бизнес-логика и интеграции
    │   └── resources/
    │       ├── application.properties
    │       └── static/       # HTML, CSS, JS
    └── test/                 # Тесты контроллеров, сервисов и безопасности
```

## Локальная разработка и тестирование

Для запуска вне Docker требуется JDK 17. Поднимите инфраструктуру:

```bash
docker compose up -d db mailpit
```

После исправления конфигурации задайте переменные окружения (через IDE или shell). Spring Boot не загружает `.env` автоматически при обычном запуске Maven. Для SMTP вне Docker задайте `SPRING_MAIL_HOST=localhost` и `SPRING_MAIL_PORT=1025`. База по умолчанию — `jdbc:postgresql://localhost:5432/afisha_db`, локальные реквизиты Compose — `postgres/postgres`.

```bash
./mvnw spring-boot:run
./mvnw test
./mvnw clean package
```

В Windows используйте `mvnw.cmd` вместо `./mvnw`. Тесты, требующие контекста приложения, могут нуждаться в доступной БД и необходимых переменных окружения.

## Безопасность

- Пароли хешируются BCrypt; авторизация защищённых операций основана на JWT и ролях.
- Не добавляйте `.env`, JWT-ключи, токены API и платёжные секреты в Git.
- Опубликованные ранее секреты следует считать скомпрометированными и заменить (включая тестовые реквизиты).
- Текущая конфигурация предназначена для разработки: перед production необходимо отключить подробное TRACE/DEBUG-логирование, настроить HTTPS, безопасные реквизиты БД, управление секретами и миграции схемы вместо `ddl-auto=update`.
- Проверяйте точное соответствие `APP_ORIGIN` адресу, через который открыт frontend.

## Автор

Разработка: [p6xel-java](https://github.com/p6xel-java)
