# Lab Equipment — учёт оборудования учебной лаборатории

Учебный проект для КТ по Git, Docker, Docker Compose, архитектуре и финальному проекту курса «Введение в DevSecOps». КТ по Linux в этот комплект не входит.

**Сценарий:** лаборант добавляет прибор в каталог, студент бронирует его, система проверяет прибор и записывает событие. После перезапуска контейнеров данные остаются в PostgreSQL.

## Состав системы

| Сервис | Роль | API |
| --- | --- | --- |
| `gateway` | входная точка на порту 8080, маршрутизация запросов | `/api/*` |
| `equipment` | CRUD каталога оборудования, кэш списка в Redis | `/equipment` |
| `reservations` | бронирования, HTTP-запросы к `equipment` и `audit` | `/reservations` |
| `audit` | журнал событий бронирования | `/events` |
| `db` | общая PostgreSQL 16, таблицы трёх сервисов | внутренний порт 5432 |
| `redis` | кэш ответа каталога на 30 секунд | внутренний порт 6379 |

Внешний доступ есть только к `gateway`; сервисы и базы находятся в сети Compose `appnet`. Каждый Java-сервис имеет собственные API, папку и Dockerfile. Настройки адресов и подключения передаются через `environment`.

## Запуск в Windows PowerShell

Требуются Docker Desktop с движком WSL 2 и свободный порт 8080. Откройте PowerShell в корне этого репозитория:

```powershell
docker compose up --build -d
docker compose ps
Invoke-RestMethod http://localhost:8080/health
```

Первый запуск скачивает образы и может занять несколько минут. Для проверки всех API и сохранения данных:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\verify.ps1
```

Проверка вручную:

```powershell
$item = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/equipment -ContentType 'application/json' -Body '{"name":"Микроскоп","category":"Оптика"}'
Invoke-RestMethod http://localhost:8080/api/equipment
Invoke-RestMethod -Method Put -Uri "http://localhost:8080/api/equipment/$($item.id)" -ContentType 'application/json' -Body '{"name":"Микроскоп М-1","category":"Оптика","available":true}'
$booking = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/reservations -ContentType 'application/json' -Body ("{`"equipmentId`":$($item.id),`"borrower`":`"Студент`"}")
Invoke-RestMethod http://localhost:8080/api/reservations
Invoke-RestMethod http://localhost:8080/api/events
```

Остановить систему с сохранением данных:

```powershell
docker compose down
```

После нового `docker compose up -d` данные остаются в named volume `db_data`. Команда `docker compose down -v` **удаляет данные** и для проверки сохранения не используется.

## КТ

| КТ | Где результат |
| --- | --- |
| Git | локальная история этого репозитория, ветки `feature/*`, [описание конфликта](git-conflict.md) |
| Контейнер | [самостоятельный API](stages/kt-container/README.md), Dockerfile и вывод проверки в `evidence/kt-container.txt` |
| Compose | этот `docker-compose.yml`, CRUD API, PostgreSQL и результаты в `evidence/kt-compose.txt` |
| Архитектура | [описание и схемы C4](docs/architecture.md), редактируемый `.drawio` и PNG |
| Финальный проект | вся система, сценарий и результаты в `evidence/final-project.txt` |

Тема индивидуальная. Её уникальность среди работ группы нужно подтвердить у преподавателя. Публичный GitHub-репозиторий не создаётся автоматически из локального проекта; для КТ Git и финальной сдачи его нужно опубликовать после проверки.

## Технологии и проверки

Java 21 (`HttpServer`, JDBC), PostgreSQL 16, Redis 7, Nginx, Docker Compose. Драйвер pgJDBC 42.7.15 лежит в `lib/`. Сервис `equipment` использует подготовленные SQL-запросы. `reservations` по HTTP проверяет наличие прибора и отправляет событие в `audit`.

```powershell
docker compose ps
docker compose logs equipment
docker compose logs reservations
docker compose logs audit
```

Для локальной учебной демонстрации Compose имеет пароль БД по умолчанию. Перед публикацией или развёртыванием вне ноутбука задайте свой через переменную среды `DB_PASSWORD`; не храните реальный пароль в Git.
