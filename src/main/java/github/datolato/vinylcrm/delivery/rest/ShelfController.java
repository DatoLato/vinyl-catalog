package github.datolato.vinylcrm.delivery.rest;

import github.datolato.vinylcrm.delivery.rest.dto.Dtos;
import github.datolato.vinylcrm.domain.Copy;
import github.datolato.vinylcrm.domain.Release;
import github.datolato.vinylcrm.service.CopyService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Публичные полки: read-only, без авторизации — ссылку можно просто открыть.
 * Закрытые и несуществующие полки отвечают одинаково (404).
 * Содержимое урезано до «презентационного»: без грейдингов, полок, заметок,
 * цен и дат покупки — их решает Dtos.PublicCopyDto.
 */
@RestController
public class ShelfController {

    private final CopyService service;

    public ShelfController(CopyService service) { this.service = service; }

    @GetMapping("/api/v1/users/{username}/copies")
    public List<Dtos.PublicCopyDto> shelf(@PathVariable String username) {
        return service.publicCopies(username).stream()
                .map(ShelfController::toPublic)
                .toList();
    }

    static Dtos.PublicCopyDto toPublic(Copy c) {
        Release r = c.getRelease();
        var brief = new Dtos.ReleaseBrief(
                r.getId(), r.getDiscogsId(), r.getArtist(), r.getTitle(),
                r.getYear(), r.getCountry(), r.getFormat(), r.getColor(),
                r.getLabel(), r.getCatalogNumber(), r.getCoverThumbUrl(),
                null, List.of());
        return new Dtos.PublicCopyDto(c.getId(), c.getStatus().name(), c.getCreatedAt(), brief);
    }
}
