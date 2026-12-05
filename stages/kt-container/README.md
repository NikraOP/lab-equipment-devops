# КТ «Контейнер»

Самостоятельная первая версия API по общей теме. Она не требует PostgreSQL и содержит `GET /health` и `GET /equipment`. Это этап до подключения базы и Compose.

Из этой папки в Windows PowerShell:

```powershell
$javac = 'C:\Program Files\JetBrains\IntelliJ IDEA 2025.2.1\jbr\bin\javac.exe'
& $javac -encoding UTF-8 Main.java
& 'C:\Program Files\JetBrains\IntelliJ IDEA 2025.2.1\jbr\bin\java.exe' Main
```

В другом терминале проверьте `Invoke-RestMethod http://localhost:8080/equipment`, затем остановите Java `Ctrl+C`.

Проверка контейнера:

```powershell
docker build -t lab-equipment-standalone .
docker run -d --name lab-equipment-standalone -p 8080:8080 lab-equipment-standalone
docker ps
Invoke-RestMethod http://localhost:8080/health
Invoke-RestMethod http://localhost:8080/equipment
docker logs lab-equipment-standalone
docker stop lab-equipment-standalone
docker rm lab-equipment-standalone
```

Если финальный Compose-проект уже запущен, сначала остановите его командой `docker compose down` в корне проекта: оба варианта используют порт 8080.
