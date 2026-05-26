APP_URL  := http://localhost:8080
COMPOSE  := docker compose

.PHONY: help up down restart build docker-build run clean logs \
        logs-app db demo demo-register demo-login otp-file test test-keep

# ─── Справка ────────────────────────────────────────────────────────────────

help:
	@echo ""
	@echo "  Команды:"
	@echo ""
	@echo "  Запуск / остановка"
	@echo "    make up              — поднять все сервисы в Docker"
	@echo "    make down            — остановить все сервисы"
	@echo "    make restart         — перезапустить контейнер приложения"
	@echo "    make clean           — остановить + удалить тома + очистить сборку"
	@echo ""
	@echo "  Разработка"
	@echo "    make run             — запустить приложение локально (нужна БД)"
	@echo "    make build           — собрать JAR (без тестов)"
	@echo "    make docker-build    — собрать Docker-образ"
	@echo "    make test            — интеграционные тесты (поднимает/останавливает контейнеры)"
	@echo "    make test-keep       — то же, но оставить контейнеры работать"
	@echo ""
	@echo "  Логи"
	@echo "    make logs            — логи всех сервисов"
	@echo "    make logs-app        — логи только приложения"
	@echo ""
	@echo "  База данных"
	@echo "    make db              — открыть psql внутри контейнера PostgreSQL"
	@echo ""
	@echo "  Демо-запросы"
	@echo "    make demo            — зарегистрировать admin + user и войти"
	@echo ""

# ─── Запуск / остановка ─────────────────────────────────────────────────────

up:
	$(COMPOSE) up -d
	@echo "Сервисы запущены."
	@echo "  Приложение:  $(APP_URL)"
	@echo "  MailHog UI:  http://localhost:8025"

down:
	$(COMPOSE) down

restart:
	$(COMPOSE) restart app

clean:
	$(COMPOSE) down -v
	mvn clean -q

# ─── Разработка ─────────────────────────────────────────────────────────────

run:
	mvn spring-boot:run

build:
	mvn clean package -DskipTests -q
	@echo "JAR собран: target/*.jar"

docker-build:
	$(COMPOSE) build app

# ─── Логи ───────────────────────────────────────────────────────────────────

logs:
	$(COMPOSE) logs -f

logs-app:
	$(COMPOSE) logs -f app

# ─── База данных ─────────────────────────────────────────────────────────────

db:
	$(COMPOSE) exec postgres psql -U otp -d otpdb

# ─── Демо-запросы ────────────────────────────────────────────────────────────

demo: demo-register demo-login

demo-register:
	@echo "\n>>> Регистрация администратора:"
	@curl -s -X POST $(APP_URL)/auth/register \
		-H "Content-Type: application/json" \
		-d '{"login":"admin","password":"admin123","role":"ADMIN"}' | python3 -m json.tool
	@echo "\n>>> Регистрация пользователя:"
	@curl -s -X POST $(APP_URL)/auth/register \
		-H "Content-Type: application/json" \
		-d '{"login":"user1","password":"user123","role":"USER"}' | python3 -m json.tool

demo-login:
	@echo "\n>>> Вход под пользователем (токен):"
	@curl -s -X POST $(APP_URL)/auth/login \
		-H "Content-Type: application/json" \
		-d '{"login":"user1","password":"user123"}' | python3 -m json.tool

# Запустить интеграционные тесты (поднимает и останавливает контейнеры)
test:
	./test_integration.sh

# Запустить интеграционные тесты, оставив контейнеры запущенными
test-keep:
	./test_integration.sh --keep

# Прочитать OTP-коды из файла внутри контейнера
otp-file:
	$(COMPOSE) exec app cat otp_codes.txt 2>/dev/null || echo "(файл пуст или не создан)"
