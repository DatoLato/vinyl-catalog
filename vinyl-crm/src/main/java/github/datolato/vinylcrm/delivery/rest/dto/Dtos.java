package github.datolato.vinylcrm.delivery.rest.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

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

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record ReleaseBrief(
            Long id,
            Long discogsId,
            String artist,
            String title,
            Integer year,
            String label,
            String catalogNumber,
            String coverThumbUrl) {}

    /** PATCH принимает и camelCase, и snake_case (через @JsonAlias) — как удобнее клиенту. */
    public record UpdateCopyRequest(
            String status,
            @JsonAlias("condition_media") String conditionMedia,
            @JsonAlias("condition_sleeve") String conditionSleeve,
            Boolean digitized,
            String shelf,
            String notes,
            @JsonAlias("purchase_date") String purchaseDate,
            @JsonAlias("purchase_price") String purchasePrice) {}

    public record ErrorResponse(String error) {}
}
