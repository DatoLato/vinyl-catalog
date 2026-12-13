-- Схема CRM винильной коллекции (Postgres 14+).
-- Внешний источник истины по релизам — Discogs: локальный кэш в releases,
-- физические экземпляры пластинок — в copies.

-- ---------- Кэш релизов из Discogs ----------
CREATE TABLE releases (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Discogs release id (числовой) — стабильный внешний ключ на базу Discogs
    discogs_id      BIGINT NOT NULL UNIQUE,
    artist          TEXT    NOT NULL,
    title           TEXT    NOT NULL,
    year            INT,
    country         TEXT,
    label           TEXT,
    catalog_number  TEXT,
    format          TEXT,
    cover_url       TEXT,
    cover_thumb_url TEXT,
    resource_url    TEXT,
    raw             JSONB   NOT NULL DEFAULT '{}'::jsonb,
    fetched_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

COMMENT ON TABLE releases IS 'Кэш релизов из Discogs; upsert по discogs_id';

-- ---------- Трек-лист релиза ----------
CREATE TABLE release_tracks (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    release_id BIGINT NOT NULL REFERENCES releases(id) ON DELETE CASCADE,
    -- позиция как в Discogs: "A1", "B2" — уже кодирует сторону винила
    position   TEXT NOT NULL DEFAULT '',
    title      TEXT NOT NULL,
    duration   TEXT NOT NULL DEFAULT '',
    UNIQUE (release_id, position)
);

CREATE INDEX release_tracks_release_idx ON release_tracks (release_id);

-- ---------- Физические экземпляры (собственная коллекция) ----------
CREATE TABLE copies (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    release_id       BIGINT NOT NULL REFERENCES releases(id) ON DELETE RESTRICT,
    -- нормализованный штрих-код с наклейки, по которому нашли релиз;
    -- храним на копии: у одного релиза может быть несколько экземпляров
    barcode          TEXT,
    status           TEXT NOT NULL DEFAULT 'owned'
                     CHECK (status IN ('owned', 'for_sale', 'wanted')),
    -- грейдинг винила и конверта: Mint / Near Mint / Very Good Plus / ...
    condition_media  TEXT CHECK (condition_media IN
                     ('M', 'NM', 'VG+', 'VG', 'G+', 'G', 'F', 'P')),
    condition_sleeve TEXT CHECK (condition_sleeve IN
                     ('M', 'NM', 'VG+', 'VG', 'G+', 'G', 'F', 'P')),
    digitized        BOOLEAN NOT NULL DEFAULT FALSE,
    digitized_at     TIMESTAMPTZ,
    shelf            TEXT,
    notes            TEXT,
    purchase_date    DATE,
    purchase_price   NUMERIC(10, 2),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX copies_release_idx ON copies (release_id);
CREATE INDEX copies_barcode_idx ON copies (barcode);
CREATE INDEX copies_status_idx  ON copies (status);
-- «что ещё не оцифровано» — самый частый фильтр
CREATE INDEX copies_digitized_idx ON copies (digitized) WHERE NOT digitized;

-- ---------- updated_at ----------
CREATE OR REPLACE FUNCTION set_updated_at() RETURNS trigger AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER copies_set_updated_at
    BEFORE UPDATE ON copies
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();


ALTER TABLE copies ADD CONSTRAINT uq_copies_barcode UNIQUE (barcode);