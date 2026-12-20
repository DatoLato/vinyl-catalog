package github.datolato.vinylcrm.delivery.rest;

import github.datolato.vinylcrm.delivery.rest.dto.Dtos;
import github.datolato.vinylcrm.domain.Copy;
import github.datolato.vinylcrm.domain.Release;
import github.datolato.vinylcrm.security.VinylUserPrincipal;
import github.datolato.vinylcrm.service.CopyService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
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

    /** GET /api/v1/users?q= — каталог публичных полок для вкладки «Поиск». */
    @GetMapping("/api/v1/users")
    public List<Dtos.PublicUserDto> search(
            @RequestParam(required = false) String q,
            @AuthenticationPrincipal VinylUserPrincipal user) {
        // Каталог открыт и без токена; с токеном — исключаем свою полку.
        String exclude = (user == null) ? null : user.username();
        return service.searchShelves(q, exclude).stream()
                .map(row -> new Dtos.PublicUserDto(row.username(), row.copies()))
                .toList();
    }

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
