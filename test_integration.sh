#!/usr/bin/env bash
# Интеграционное тестирование OTP Service
#
# Поднимает контейнеры, прогоняет запросы ко всем основным эндпоинтам,
# проверяет ответы. По завершении останавливает контейнеры (если не передан --keep).
#
# Использование:
#   ./test_integration.sh          — запустить и остановить контейнеры после теста
#   ./test_integration.sh --keep   — оставить контейнеры запущенными

set -uo pipefail

BASE_URL="http://localhost:8080"
MAILHOG_URL="http://localhost:8025"
KEEP_CONTAINERS=false

for arg in "$@"; do
  [[ "$arg" == "--keep" ]] && KEEP_CONTAINERS=true
done

# ─── Цвета и счётчики ────────────────────────────────────────────────────────

RED='\033[0;31m'
GREEN='\033[0;32m'
CYAN='\033[0;36m'
BOLD='\033[1m'
NC='\033[0m'

PASS_COUNT=0
FAIL_COUNT=0

pass() {
  echo -e "  ${GREEN}✓${NC} $1"
  PASS_COUNT=$((PASS_COUNT + 1))
}

fail() {
  echo -e "  ${RED}✗${NC} $1"
  FAIL_COUNT=$((FAIL_COUNT + 1))
}

section() {
  echo -e "\n${CYAN}${BOLD}▸ $1${NC}"
}

# ─── Вспомогательные функции ─────────────────────────────────────────────────

# Выполнить HTTP-запрос; вывод: "<тело>|||<статус>"
do_request() {
  local method="$1" url="$2"
  shift 2
  curl -s -w "|||%{http_code}" -X "$method" "$url" "$@" 2>/dev/null || echo "|||000"
}

# Извлечь HTTP-статус из "тело|||статус"  (работает на BSD и GNU grep)
get_status() {
  echo "$1" | grep -oE '\|\|\|[0-9]+$' | sed 's/|||//' || echo "000"
}

# Извлечь тело ответа (убрать суффикс |||NNN)
get_body() {
  echo "$1" | sed 's/|||[0-9]*$//' || true
}

assert_status() {
  local label="$1" expected="$2" actual="$3"
  if [[ "$actual" == "$expected" ]]; then
    pass "$label (HTTP $actual)"
  else
    fail "$label (ожидался HTTP $expected, получен $actual)"
  fi
}

assert_body_contains() {
  local label="$1" pattern="$2" body="$3"
  if echo "$body" | grep -qF "$pattern" 2>/dev/null; then
    pass "$label"
  else
    fail "$label (строка '$pattern' не найдена в ответе)"
  fi
}

# Извлечь значение строкового JSON-поля через Python3
json_field() {
  local body="$1" field="$2"
  echo "$body" | python3 -c "
import sys, json
try:
    d = json.load(sys.stdin)
    v = d.get('$field', '')
    if v: print(v)
except Exception:
    pass
" 2>/dev/null || true
}

# Проверить наличие нужных инструментов
check_deps() {
  local missing=0
  for cmd in curl docker python3; do
    if ! command -v "$cmd" &>/dev/null; then
      echo "Не найдена утилита: $cmd"
      missing=$((missing + 1))
    fi
  done
  [[ $missing -gt 0 ]] && { echo "Установите недостающие утилиты и повторите."; exit 1; }
}

# ─── Подготовка ──────────────────────────────────────────────────────────────

check_deps

section "Запуск контейнеров"

echo "  Останавливаем старые контейнеры (если есть)..."
docker compose down -v --remove-orphans 2>/dev/null || true

echo "  Поднимаем сервисы..."
docker compose up -d --build

echo "  Ждём готовности приложения (до 10 минут при первой сборке)..."
READY=false
for i in $(seq 1 120); do
  http_code=$(curl -s -o /dev/null -w "%{http_code}" --max-time 3 \
    -X POST "$BASE_URL/auth/login" \
    -H "Content-Type: application/json" \
    -d '{}' 2>/dev/null) || http_code="000"

  if [[ "$http_code" =~ ^[1-5][0-9]{2}$ ]]; then
    echo "  Приложение готово (попытка $i из 120)"
    READY=true
    break
  fi

  (( i % 10 == 0 )) && echo "  Ждём... попытка $i/120 (последний код: $http_code)"
  sleep 5
done

if [[ "$READY" == "false" ]]; then
  echo -e "  ${RED}Приложение не запустилось за 10 минут. Логи:${NC}"
  docker compose logs app | tail -40
  [[ "$KEEP_CONTAINERS" == "false" ]] && docker compose down -v
  exit 1
fi

# ─── 1. Регистрация ───────────────────────────────────────────────────────────

section "Регистрация"

ADMIN_REG=$(do_request POST "$BASE_URL/auth/register" \
  -H "Content-Type: application/json" \
  -d '{"login":"admin","password":"admin123","role":"ADMIN"}')
assert_status "Регистрация администратора" "200" "$(get_status "$ADMIN_REG")"

USER_REG=$(do_request POST "$BASE_URL/auth/register" \
  -H "Content-Type: application/json" \
  -d '{"login":"testuser","password":"user123","role":"USER"}')
assert_status "Регистрация пользователя" "200" "$(get_status "$USER_REG")"

ADMIN2_REG=$(do_request POST "$BASE_URL/auth/register" \
  -H "Content-Type: application/json" \
  -d '{"login":"admin2","password":"admin123","role":"ADMIN"}')
assert_status "Запрет второго администратора" "400" "$(get_status "$ADMIN2_REG")"

DUP_REG=$(do_request POST "$BASE_URL/auth/register" \
  -H "Content-Type: application/json" \
  -d '{"login":"testuser","password":"x","role":"USER"}')
assert_status "Запрет дубликата логина" "400" "$(get_status "$DUP_REG")"

# ─── 2. Вход ─────────────────────────────────────────────────────────────────

section "Вход"

ADMIN_LOGIN=$(do_request POST "$BASE_URL/auth/login" \
  -H "Content-Type: application/json" \
  -d '{"login":"admin","password":"admin123"}')
assert_status "Вход администратора" "200" "$(get_status "$ADMIN_LOGIN")"
ADMIN_TOKEN=$(json_field "$(get_body "$ADMIN_LOGIN")" "token")
if [[ -n "$ADMIN_TOKEN" ]]; then
  pass "Токен администратора получен"
else
  fail "Токен администратора пустой — дальнейшие admin-тесты могут не пройти"
  ADMIN_TOKEN="invalid"
fi

USER_LOGIN=$(do_request POST "$BASE_URL/auth/login" \
  -H "Content-Type: application/json" \
  -d '{"login":"testuser","password":"user123"}')
assert_status "Вход пользователя" "200" "$(get_status "$USER_LOGIN")"
USER_TOKEN=$(json_field "$(get_body "$USER_LOGIN")" "token")
if [[ -n "$USER_TOKEN" ]]; then
  pass "Токен пользователя получен"
else
  fail "Токен пользователя пустой — дальнейшие user-тесты могут не пройти"
  USER_TOKEN="invalid"
fi

WRONG_LOGIN=$(do_request POST "$BASE_URL/auth/login" \
  -H "Content-Type: application/json" \
  -d '{"login":"admin","password":"wrongpassword"}')
assert_status "Неверный пароль → 401" "401" "$(get_status "$WRONG_LOGIN")"

# ─── 3. Разграничение ролей ───────────────────────────────────────────────────

section "Разграничение ролей"

USER_TO_ADMIN=$(do_request GET "$BASE_URL/admin/users" \
  -H "Authorization: Bearer $USER_TOKEN")
assert_status "USER → /admin/users запрещён (403)" "403" "$(get_status "$USER_TO_ADMIN")"

ADMIN_TO_OTP=$(do_request POST "$BASE_URL/otp/generate" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"operationId":"x","channel":"FILE"}')
assert_status "ADMIN → /otp/generate запрещён (403)" "403" "$(get_status "$ADMIN_TO_OTP")"

NO_AUTH=$(do_request GET "$BASE_URL/admin/users")
STATUS_NO_AUTH=$(get_status "$NO_AUTH")
if [[ "$STATUS_NO_AUTH" == "401" || "$STATUS_NO_AUTH" == "403" ]]; then
  pass "Без токена → $STATUS_NO_AUTH"
else
  fail "Без токена ожидался 401 или 403, получен $STATUS_NO_AUTH"
fi

# ─── 4. Административные эндпоинты ───────────────────────────────────────────

section "Административные эндпоинты"

USERS_LIST=$(do_request GET "$BASE_URL/admin/users" \
  -H "Authorization: Bearer $ADMIN_TOKEN")
assert_status "Список пользователей" "200" "$(get_status "$USERS_LIST")"
assert_body_contains "testuser в списке" "testuser" "$(get_body "$USERS_LIST")"

USERS_BODY=$(get_body "$USERS_LIST")
if echo "$USERS_BODY" | grep -qF '"login":"admin"' 2>/dev/null; then
  fail "Администратор не должен быть в списке"
else
  pass "Администратор отсутствует в списке"
fi

GET_CONFIG=$(do_request GET "$BASE_URL/admin/config" \
  -H "Authorization: Bearer $ADMIN_TOKEN")
assert_status "Получить конфигурацию OTP" "200" "$(get_status "$GET_CONFIG")"

UPD_CONFIG=$(do_request PUT "$BASE_URL/admin/config" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"codeLength":8,"ttlSeconds":600}')
assert_status "Обновить конфигурацию OTP" "200" "$(get_status "$UPD_CONFIG")"

GET_CONFIG2=$(do_request GET "$BASE_URL/admin/config" \
  -H "Authorization: Bearer $ADMIN_TOKEN")
assert_body_contains "codeLength обновился до 8" '"codeLength":8' "$(get_body "$GET_CONFIG2")"
assert_body_contains "ttlSeconds обновился до 600" '"ttlSeconds":600' "$(get_body "$GET_CONFIG2")"

# Возвращаем стандартные значения
do_request PUT "$BASE_URL/admin/config" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"codeLength":6,"ttlSeconds":300}' > /dev/null

BAD_CONFIG=$(do_request PUT "$BASE_URL/admin/config" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"codeLength":1,"ttlSeconds":300}')
assert_status "Невалидная длина кода → 400" "400" "$(get_status "$BAD_CONFIG")"

# ─── 5. OTP: канал FILE ───────────────────────────────────────────────────────

section "OTP: канал FILE"

GEN_FILE=$(do_request POST "$BASE_URL/otp/generate" \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"operationId":"test-op-file","channel":"FILE"}')
assert_status "Генерация OTP (FILE)" "200" "$(get_status "$GEN_FILE")"

sleep 1

FILE_CODE=$(docker compose exec -T app \
  grep "test-op-file" /app/otp_codes.txt 2>/dev/null \
  | tail -1 \
  | grep -oE 'code=[0-9]+' \
  | sed 's/code=//' \
  || true)

if [[ -n "$FILE_CODE" ]]; then
  pass "OTP-код из файла прочитан: $FILE_CODE"
else
  fail "Не удалось прочитать OTP из otp_codes.txt в контейнере"
  FILE_CODE="000000"
fi

VAL_OK=$(do_request POST "$BASE_URL/otp/validate" \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"operationId\":\"test-op-file\",\"code\":\"$FILE_CODE\"}")
assert_status "Валидация верного кода (FILE)" "200" "$(get_status "$VAL_OK")"

VAL_REUSE=$(do_request POST "$BASE_URL/otp/validate" \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"operationId\":\"test-op-file\",\"code\":\"$FILE_CODE\"}")
assert_status "Повторная валидация использованного кода → 400" "400" "$(get_status "$VAL_REUSE")"

VAL_WRONG=$(do_request POST "$BASE_URL/otp/validate" \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"operationId":"test-op-file","code":"000000"}')
assert_status "Валидация неверного кода → 400" "400" "$(get_status "$VAL_WRONG")"

# ─── 6. OTP: канал EMAIL ──────────────────────────────────────────────────────

section "OTP: канал EMAIL"

# Очищаем MailHog перед тестом
curl -s -X DELETE "$MAILHOG_URL/api/v1/messages" > /dev/null 2>&1 || true

GEN_EMAIL=$(do_request POST "$BASE_URL/otp/generate" \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"operationId":"test-op-email","channel":"EMAIL","destination":"test@example.com"}')
assert_status "Генерация OTP (EMAIL)" "200" "$(get_status "$GEN_EMAIL")"

sleep 2

# Читаем код из MailHog через Python3.
# MailHog может кодировать тело письма в base64 (кириллица), поэтому декодируем.
EMAIL_CODE=$(curl -s "$MAILHOG_URL/api/v2/messages?limit=5" 2>/dev/null | python3 -c "
import sys, json, re, base64

try:
    data = json.load(sys.stdin)
    for item in data.get('items', []):
        content = item.get('Content', {})
        body = content.get('Body', '')
        headers = content.get('Headers', {})
        encoding = headers.get('Content-Transfer-Encoding', [''])[0].lower().strip()
        if encoding == 'base64':
            clean = body.replace('\r\n', '').replace('\n', '').replace(' ', '')
            try:
                body = base64.b64decode(clean).decode('utf-8')
            except Exception:
                pass
        match = re.search(r'\b([0-9]{4,12})\b', body)
        if match:
            print(match.group(1))
            break
except Exception:
    pass
" 2>/dev/null || true)

if [[ -n "$EMAIL_CODE" ]]; then
  pass "OTP-код из MailHog прочитан: $EMAIL_CODE"
else
  fail "Не удалось прочитать OTP из MailHog (письмо не пришло?)"
  EMAIL_CODE="000000"
fi

VAL_EMAIL=$(do_request POST "$BASE_URL/otp/validate" \
  -H "Authorization: Bearer $USER_TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"operationId\":\"test-op-email\",\"code\":\"$EMAIL_CODE\"}")
assert_status "Валидация верного кода (EMAIL)" "200" "$(get_status "$VAL_EMAIL")"

# ─── 7. Удаление пользователя ─────────────────────────────────────────────────

section "Удаление пользователя"

USERS_JSON=$(do_request GET "$BASE_URL/admin/users" \
  -H "Authorization: Bearer $ADMIN_TOKEN")

USER_ID=$(get_body "$USERS_JSON" | python3 -c "
import sys, json
try:
    users = json.load(sys.stdin)
    if users:
        print(users[0]['id'])
except Exception:
    pass
" 2>/dev/null || true)

if [[ -n "$USER_ID" && "$USER_ID" != "0" ]]; then
  DEL_USER=$(do_request DELETE "$BASE_URL/admin/users/$USER_ID" \
    -H "Authorization: Bearer $ADMIN_TOKEN")
  assert_status "Удаление пользователя (id=$USER_ID)" "200" "$(get_status "$DEL_USER")"

  USERS_AFTER=$(do_request GET "$BASE_URL/admin/users" \
    -H "Authorization: Bearer $ADMIN_TOKEN")
  if echo "$(get_body "$USERS_AFTER")" | grep -qF "testuser" 2>/dev/null; then
    fail "Пользователь всё ещё в списке после удаления"
  else
    pass "Пользователь исчез из списка после удаления"
  fi
else
  fail "Не удалось определить ID пользователя для удаления"
fi

# ─── Итог ────────────────────────────────────────────────────────────────────

echo -e "\n──────────────────────────────────────────"
TOTAL=$((PASS_COUNT + FAIL_COUNT))
echo -e "  Тестов:  $TOTAL"
echo -e "  ${GREEN}Прошло:  $PASS_COUNT${NC}"
if [[ $FAIL_COUNT -gt 0 ]]; then
  echo -e "  ${RED}Упало:   $FAIL_COUNT${NC}"
else
  echo -e "  Упало:   $FAIL_COUNT"
fi
echo -e "──────────────────────────────────────────\n"

if [[ "$KEEP_CONTAINERS" == "false" ]]; then
  echo "Останавливаем контейнеры..."
  docker compose down -v
fi

[[ $FAIL_COUNT -eq 0 ]] && exit 0 || exit 1
