-- Цвет/вариант винила: вытягивается из описаний формата Discogs
-- (например "Red", "Coke Bottle Clear", "Blue Marble"). NULL — обычный чёрный
-- или цвет не указан в релизе.
ALTER TABLE releases ADD COLUMN color TEXT;

COMMENT ON COLUMN releases.color IS 'Цвет/вариант винила из формата Discogs';
