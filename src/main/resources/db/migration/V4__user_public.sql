-- Публичная полка: переключатель уровня пользователя (вся коллекция целиком).
-- По умолчанию все полки закрыты.
ALTER TABLE users ADD COLUMN is_public BOOLEAN NOT NULL DEFAULT FALSE;
