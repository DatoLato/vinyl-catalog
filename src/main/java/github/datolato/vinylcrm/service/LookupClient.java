package github.datolato.vinylcrm.service;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Optional;

/** Клиент к Go-сервису lookup: поиск релиза по штрих-коду в Discogs. */
@Service
public class LookupClient {

    private final RestClient rest;

    public LookupClient(RestClient.Builder builder,
                        @Value("${lookup.base-url}") String baseUrl) {
        this.rest = builder.baseUrl(baseUrl).build();
    }

    /** Результат поиска: найденный релиз и нормализованный баркод. */
    public record ReleaseInfo(String barcode, ReleaseDto release) {}

    /**
     * Ищет релиз по штрих-коду. Пустой Optional — не найдено (404).
     * Ошибки транспорта и лимиты оборачиваются в LookupUnavailable.
     */
    public Optional<ReleaseInfo> lookup(String barcode) {
        LookupResponse resp;
        try {
            resp = rest.get()
                    .uri("/api/v1/lookup?barcode={b}&tracks=1", barcode)
                    .retrieve()
                    .body(LookupResponse.class);
        } catch (RestClientResponseException e) {
            int code = e.getStatusCode().value();
            if (code == 404) {
                return Optional.empty();
            }
            if (code == 400) {
                throw new Exceptions.BadRequest("некорректный штрих-код: " + barcode);
            }
            throw new Exceptions.LookupUnavailable("lookup: HTTP " + code + ": " + e.getResponseBodyAsString());
        } catch (Exception e) {
            throw new Exceptions.LookupUnavailable("lookup: недоступен: " + e.getMessage());
        }
        if (resp == null || resp.release() == null) {
            return Optional.empty();
        }
        return Optional.of(new ReleaseInfo(resp.barcode(), resp.release()));
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record LookupResponse(String barcode, ReleaseDto release) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record ReleaseDto(
            Long id,
            String title,
            String artist,
            String year,
            String country,
            String format,
            String color,
            String label,
            String catalogNumber,
            String coverUrl,
            String coverThumbUrl,
            List<TrackDto> tracks) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record TrackDto(String position, String title, String duration) {}
}
