-- Пользователи и владение копиями.
-- Релизы (кэш Discogs) остаются общими: их содержимое одинаково для всех.
CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username      TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Владелец копии. Nullable исторически: копии, добавленные до внедрения
-- авторизации, первый зарегистрированный пользователь забирает себе
-- (AuthService.register → copies.adoptOrphans).
ALTER TABLE copies ADD COLUMN user_id BIGINT REFERENCES users(id) ON DELETE CASCADE;
CREATE INDEX copies_user_idx ON copies (user_id);
