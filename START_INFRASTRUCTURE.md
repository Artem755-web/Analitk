# Запуск Redis і Kafka для локального запуску Analitik

Якщо Spring Boot запускається з IntelliJ у Windows, Redis і Kafka мають бути доступні на `127.0.0.1:6379` та `localhost:9092`.

1. Відкрий WSL Ubuntu.
2. Перейди до каталогу `infrastructure` усередині проєкту. Наприклад:

   ```bash
   cd /mnt/c/Users/Vitalii/Desktop/Analitik1/infrastructure
   ```

3. Запусти обидва сервіси, передавши Compose шлях до `.env` у корені проєкту:

   ```bash
   docker compose --env-file ../.env up -d redis kafka
   ```

4. Перевір стан:

   ```bash
   docker compose ps
   ```

   Дочекайся стану `healthy` для Redis і Kafka. Якщо сервіс не стає healthy, перевір його журнал:

   ```bash
   docker compose logs --tail=100 redis
   docker compose logs --tail=100 kafka
   ```

5. Лише після цього запускай Spring Boot з IntelliJ. У локальному режимі конфігурація використовує Redis `127.0.0.1:6379` і Kafka `localhost:9092`.

`TimeoutException: Timed out waiting for a node assignment. Call: fetchMetadata` під час старту може бути тимчасовим, якщо Kafka ще не готова. Якщо він повторюється після стану `healthy`, потрібні журнали Kafka та значення `KAFKA_BOOTSTRAP_SERVERS` (без секретів).

Не додавай `.env` до архівів або публічних репозиторіїв. Для передачі конфігурації використовуй `.env.example` без реальних ключів і паролів.
