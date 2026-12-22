-- Подписки и события для персональной ленты.
-- Подписка: кто на кого. Разрешена только на открытую полку.
CREATE TABLE subscriptions (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    subscriber_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    target_id     BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (subscriber_id, target_id)
);
CREATE INDEX subscriptions_subscriber_idx ON subscriptions (subscriber_id);

-- Событие: кто что добавил в коллекцию (ADDED) или пожелал (WANTED).
CREATE TABLE events (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    event_type TEXT NOT NULL,
    discogs_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX events_user_idx ON events (user_id, created_at DESC);
