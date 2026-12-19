package github.datolato.vinylcrm.delivery.rest;

import github.datolato.vinylcrm.delivery.rest.dto.Dtos.AddCopyRequest;
import github.datolato.vinylcrm.delivery.rest.dto.Dtos.AddWantedRequest;
import github.datolato.vinylcrm.delivery.rest.dto.Dtos.CopyDto;
import github.datolato.vinylcrm.delivery.rest.dto.Dtos.ReleaseBrief;
import github.datolato.vinylcrm.delivery.rest.dto.Dtos.TrackDto;
import github.datolato.vinylcrm.delivery.rest.dto.Dtos.UpdateCopyRequest;
import github.datolato.vinylcrm.domain.Copy;
import github.datolato.vinylcrm.domain.CopyStatus;
import github.datolato.vinylcrm.domain.Release;
import github.datolato.vinylcrm.domain.ReleaseTrack;
import github.datolato.vinylcrm.security.VinylUserPrincipal;
import github.datolato.vinylcrm.service.CopyService;
import github.datolato.vinylcrm.service.Exceptions;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/** HTTP-слой коллекции. */
@RestController
@RequestMapping("/api/v1")
public class CopyController {

    private final CopyService service;

    public CopyController(CopyService service) { this.service = service; }

    /** POST /api/v1/copies {"barcode": "..."} — добавить пластинку в коллекцию. */
    @PostMapping("/copies")
    public ResponseEntity<CopyDto> add(@AuthenticationPrincipal VinylUserPrincipal user,
                                       @Valid @RequestBody AddCopyRequest req) {
        Copy copy = service.add(user.userId(), req.barcode());
        return ResponseEntity.created(URI.create("/api/v1/copies/" + copy.getId()))
                .body(toFullDto(copy));
    }

    /** POST /api/v1/copies/wanted {"discogs_id": N} — «хочу» без баркода. */
    @PostMapping("/copies/wanted")
    public ResponseEntity<CopyDto> addWanted(@AuthenticationPrincipal VinylUserPrincipal user,
                                             @Valid @RequestBody AddWantedRequest req) {
        Copy copy = service.addWanted(user.userId(), req.discogsId());
        // Краткий DTO: релиз пришёл из кэша, его LAZY-треки не инициализированы,
        // а сессия уже закрыта — полный DTO здесь упал бы с LazyInitializationException.
        return ResponseEntity.created(URI.create("/api/v1/copies/" + copy.getId()))
                .body(toDto(copy));
    }

    /**
     * GET /api/v1/copies?q=toto&status=owned&digitized=false&shelf=A
     * q ищет одновременно по артисту и названию релиза.
     * Поиск по артисту: регистр не важен, частичное совпадение; идёт по кэшированным
     * релизам в базе — Discogs не вызывается. Фильтры (status/digitized/shelf) работают поверх.
     */
    @GetMapping("/copies")
    public List<CopyDto> list(@AuthenticationPrincipal VinylUserPrincipal user,
                              @RequestParam(required = false) String q,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) Boolean digitized,
                              @RequestParam(required = false) String shelf) {
        CopyStatus st = parseStatus(status);
        return service.list(user.userId(), st, digitized, shelf, q)
                .stream().map(CopyController::toDto).toList();
    }

    @GetMapping("/copies/{id}")
    public CopyDto get(@AuthenticationPrincipal VinylUserPrincipal user,
                       @PathVariable Long id) {
        return toFullDto(service.get(user.userId(), id));
    }

    /** PATCH /api/v1/copies/{id} — частичное обновление (не-null поля перезаписываются). */
    @PatchMapping("/copies/{id}")
    public CopyDto update(@AuthenticationPrincipal VinylUserPrincipal user,
                          @PathVariable Long id, @RequestBody UpdateCopyRequest req) {
        Copy copy = service.update(user.userId(), id, parseStatus(req.status()),
                req.conditionMedia(), req.conditionSleeve(), req.digitized(),
                req.shelf(), req.notes(), req.purchaseDate(), req.purchasePrice(),
                req.barcode());
        return toFullDto(copy);
    }

    @DeleteMapping("/copies/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal VinylUserPrincipal user,
                                       @PathVariable Long id) {
        service.delete(user.userId(), id);
        return ResponseEntity.noContent().build();
    }

    /** GET /healthz */
    @GetMapping("/healthz")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("ok");
    }

    private static CopyStatus parseStatus(String status) {
        if (status == null) return null;
        try {
            return CopyStatus.valueOf(status.trim().toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new Exceptions.BadRequest("status: допустимы owned, for_sale, wanted");
        }
    }

    /** Краткий релиз для списков: без полноразмерной обложки и трек-листа. */
    static CopyDto toDto(Copy c) {
        return new CopyDto(
                c.getId(), c.getBarcode(), c.getStatus().name(),
                c.getConditionMedia(), c.getConditionSleeve(),
                c.isDigitized(), c.getDigitizedAt(), c.getShelf(), c.getNotes(),
                c.getPurchaseDate(), c.getPurchasePrice(), c.getCreatedAt(), c.getUpdatedAt(),
                brief(c, null, null));
    }

    /** Полный релиз: cover_url и трек-лист (POST, GET /{id}, PATCH). */
    static CopyDto toFullDto(Copy c) {
        Release r = c.getRelease();
        List<TrackDto> trackList = r.getTracks().stream()
                .map(t -> new TrackDto(t.getPosition(), t.getTitle(), t.getDuration()))
                .toList();
        return new CopyDto(
                c.getId(), c.getBarcode(), c.getStatus().name(),
                c.getConditionMedia(), c.getConditionSleeve(),
                c.isDigitized(), c.getDigitizedAt(), c.getShelf(), c.getNotes(),
                c.getPurchaseDate(), c.getPurchasePrice(), c.getCreatedAt(), c.getUpdatedAt(),
                brief(c, r.getCoverUrl(), trackList));
    }

    private static ReleaseBrief brief(Copy c, String coverUrl, List<TrackDto> tracks) {
        Release r = c.getRelease();
        return new ReleaseBrief(r.getId(), r.getDiscogsId(), r.getArtist(), r.getTitle(),
                r.getYear(), r.getCountry(), r.getFormat(), r.getColor(),
                r.getLabel(), r.getCatalogNumber(), r.getCoverThumbUrl(),
                coverUrl, tracks);
    }
}
