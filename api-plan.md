# План API

Внешний адрес: `http://localhost:8080`. Nginx маршрутизирует пути `/api/*` в отдельные сервисы.

| Метод | Путь | Результат |
| --- | --- | --- |
| GET | `/health` | состояние gateway |
| GET | `/api/equipment` | список оборудования |
| POST | `/api/equipment` | создать прибор (`name`, `category`) |
| GET | `/api/equipment/{id}` | получить прибор |
| PUT | `/api/equipment/{id}` | изменить прибор (`name`, `category`, `available`) |
| DELETE | `/api/equipment/{id}` | удалить прибор |
| GET | `/api/reservations` | список бронирований |
| POST | `/api/reservations` | создать бронирование (`equipmentId`, `borrower`) |
| GET | `/api/reservations/{id}` | получить бронирование |
| DELETE | `/api/reservations/{id}` | удалить бронирование |
| GET | `/api/events` | журнал событий |

При создании бронирования сервис `reservations` запрашивает `equipment` по HTTP, затем записывает строку в PostgreSQL и посылает событие в `audit` по HTTP. `audit` сохраняет событие в той же базе в своей таблице.

Учебный API принимает плоские JSON-объекты и не реализует авторизацию. Внешний доступ к PostgreSQL и Redis не публикуется.
