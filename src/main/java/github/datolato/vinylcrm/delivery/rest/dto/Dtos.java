package github.datolato.vinylcrm.delivery.rest.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** DTO для HTTP-слоя CRM. */
public final class Dtos {

    private Dtos() {}

    public record AddCopyRequest(@NotBlank String barcode) {}

    /** Ответы — snake_case, как у Go-сервиса, чтобы клиент работал с обеими одинаково. */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record CopyDto(
            Long id,
            String barcode,
            String status,
            String conditionMedia,
            String conditionSleeve,
            boolean digitized,
            Instant digitizedAt,
            String shelf,
            String notes,
            LocalDate purchaseDate,
            BigDecimal purchasePrice,
            Instant createdAt,
            Instant updatedAt,
            ReleaseBrief release) {}

    /**
     * Данные релиза. В списках (GET /copies) coverUrl и tracks == null — краткий вид,
     * чтобы не гонять трек-листы и полноразмерные обложки пачками. В POST (добавление),
     * GET /{id} и PATCH они заполняются: cover_url — полноразмерная обложка,
     * tracks — трек-лист из кэша (position A1/B2 кодирует сторону винила).
     */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record ReleaseBrief(
            Long id,
            Long discogsId,
            String artist,
            String title,
            Integer year,
            String country,
            String format,
            String color,
            String label,
            String catalogNumber,
            String coverThumbUrl,
            String coverUrl,
            List<TrackDto> tracks) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record TrackDto(String position, String title, String duration) {}

    /** PATCH принимает и camelCase, и snake_case (через @JsonAlias) — как удобнее клиенту. */
    public record UpdateCopyRequest(
            String status,
            @JsonAlias("condition_media") String conditionMedia,
            @JsonAlias("condition_sleeve") String conditionSleeve,
            Boolean digitized,
            String shelf,
            String notes,
            @JsonAlias("purchase_date") String purchaseDate,
            @JsonAlias("purchase_price") String purchasePrice,
            String barcode) {}

    public record ErrorResponse(String error) {}

    /** POST /copies/wanted: добавить «хочу» без баркода, по релизу из кэша. */
    public record AddWantedRequest(@NotNull @JsonAlias("discogs_id") Long discogsId) {}

    /**
     * Публичная полка: только то, что чужому человеку можно видеть.
     * Полки, грейдинги, заметки, цены и даты покупки здесь отсутствуют намеренно.
     */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record PublicCopyDto(Long id, String status, Instant createdAt, ReleaseBrief release) {}

    /** Строка каталога публичных полок: имя и размер коллекции. */
    public record PublicUserDto(String username, long copies) {}
}
