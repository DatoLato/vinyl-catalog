package github.datolato.vinylcrm.service;

/** Ошибки слоя сервисов — delivery переводит их в HTTP-коды. */
public final class Exceptions {

    private Exceptions() {}

    /** Сущность не найдена в локальной базе. */
    public static class NotFound extends RuntimeException {
        public NotFound(String message) { super(message); }
    }

    /** Релиз не найден во внешнем источнике (Discogs). */
    public static class ReleaseNotFound extends RuntimeException {
        public ReleaseNotFound(String message) { super(message); }
    }

    /** Некорректные входные данные. */
    public static class BadRequest extends RuntimeException {
        public BadRequest(String message) { super(message); }
    }

    /** Нет или неверные учётные данные. */
    public static class Unauthorized extends RuntimeException {
        public Unauthorized(String message) { super(message); }
    }

    /** Go-lookup недоступен или вернул ошибку транспорта. */
    public static class LookupUnavailable extends RuntimeException {
        public LookupUnavailable(String message) { super(message); }
    }
}
