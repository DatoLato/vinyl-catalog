# vinyl-catalog — стек каталогизации винила

Три контейнера в одном docker-compose:

- **lookup** (Go, порт 8080) — поиск релиза по штрих-коду в Discogs.
- **crm** (Java 21, Spring Boot, порт 8081) — коллекция: добавление копий,
  фильтры, грейдинги, оцифровка. Flyway-миграции — здесь, применяются
  автоматически при старте (`V1__init.sql`, `V2__release_color.sql`).
- **postgres** (16) — база `vinyl_catalog`.

## Запуск

    cp .env.example .env   # вписать DISCOGS_TOKEN
    docker compose up -d --build
    docker compose logs -f crm   # дождаться "Started VinylCrmApplication"

## API lookup (Go)

    GET /api/v1/lookup?barcode=19075801121[&tracks=1]
    GET /healthz

## API crm (Java)

    POST   /api/v1/copies          {"barcode": "19075801121"} → 201
    GET    /api/v1/copies?status=owned&digitized=false&shelf=A
    GET    /api/v1/copies/{id}
    PATCH  /api/v1/copies/{id}     частичное обновление (не-null поля)
    DELETE /api/v1/copies/{id}     → 204
    GET    /healthz

PATCH принимает: status (owned/for_sale/wanted), condition_media и
condition_sleeve (M, NM, VG+, VG, G+, G, F, P), digitized (true →
digitized_at проставится автоматически), shelf, notes,
purchase_date (YYYY-MM-DD), purchase_price ("1490.00").

Коды: 200/201 ок, 400 кривые данные, 404 не найдено, 502 lookup/Discogs недоступен.

## Сценарий «навёл камеру на наклейку»

1. Flutter/клиент сканирует штрих-код → `POST /api/v1/copies {"barcode": ...}` в CRM.
2. CRM вызывает `GET /api/v1/lookup?barcode=...&tracks=1` у Go-сервиса.
3. Go ищет в Discogs, CRM кэширует релиз (`releases` + `release_tracks`)
   и создаёт копию в `copies`.

## Схема данных

`crm/src/main/resources/db/migration/V1__init.sql`:

- **releases** — кэш релизов Discogs, upsert по `discogs_id` (уникальный);
  с миграции V2 хранит также `color` — цвет/вариант винила, вытянутый из
  описаний формата Discogs (`Red`, `Coke Bottle Clear`, `Blue Marble`);
- **release_tracks** — трек-лист; позиция (`A1`, `B2`) кодирует сторону винила.
- **copies** — экземпляры: баркод наклейки, статус, грейдинг M–P, флаг
  `digitized`, полка, заметки, данные покупки.

## Замечания

- Токен держите в .env вне git.
- Тесты Go: `cd lookup && go test ./...`; тесты CRM: `cd crm && mvn test`.
