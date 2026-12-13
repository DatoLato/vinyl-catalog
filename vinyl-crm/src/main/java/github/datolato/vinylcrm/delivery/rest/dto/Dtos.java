package github.datolato.vinylcrm.delivery.rest.dto;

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

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record UpdateCopyRequest(
            String status,
            String conditionMedia,
            String conditionSleeve,
            Boolean digitized,
            String shelf,
            String notes,
            String purchaseDate,
            String purchasePrice) {}

    public record ErrorResponse(String error) {}
}
