package github.datolato.vinylcrm.service;

import github.datolato.vinylcrm.domain.Copy;
import github.datolato.vinylcrm.domain.CopyStatus;
import github.datolato.vinylcrm.domain.Release;
import github.datolato.vinylcrm.domain.ReleaseTrack;
import github.datolato.vinylcrm.repository.CopyRepository;
import github.datolato.vinylcrm.repository.ReleaseRepository;
import github.datolato.vinylcrm.repository.ReleaseTrackRepository;
import github.datolato.vinylcrm.service.LookupClient.ReleaseDto;
import github.datolato.vinylcrm.service.LookupClient.ReleaseInfo;
import github.datolato.vinylcrm.service.LookupClient.TrackDto;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Бизнес-логика коллекции: добавление копий по баркоду, ведение экземпляров. */
@Service
public class CopyService {

    private static final Set<String> CONDITIONS = Set.of("M", "NM", "VG+", "VG", "G+", "G", "F", "P");

    private final CopyRepository copies;
    private final ReleaseRepository releases;
    private final ReleaseTrackRepository tracks;
    private final LookupClient lookup;

    public CopyService(CopyRepository copies, ReleaseRepository releases,
                       ReleaseTrackRepository tracks, LookupClient lookup) {
        this.copies = copies;
        this.releases = releases;
        this.tracks = tracks;
        this.lookup = lookup;
    }

    /** Добавляет копию: ищет релиз по баркоду, кэширует его и создаёт экземпляр. */
    @Transactional
    public Copy add(String rawBarcode) {
      if (rawBarcode == null || rawBarcode.isBlank()) {
        throw new Exceptions.BadRequest("barcode обязателен");
      }
      String barcode = rawBarcode.trim();

      Optional<Copy> existing = copies.findByBarcode(barcode);
      if (existing.isPresent()) {
        return existing.get();
      }

      ReleaseInfo info = lookup.lookup(barcode)
                               .orElseThrow(() -> new Exceptions.ReleaseNotFound(
                                   "релиз по штрих-коду не найден в Discogs: " + barcode));

      Release release = upsertRelease(info.release());
      Copy copy = new Copy();
      copy.setRelease(release);
      copy.setBarcode(info.barcode());
      return copies.save(copy);
    }

    /** Кэширует релиз: создаёт или обновляет по discogs_id; трек-лист — при первом появлении. */
    private Release upsertRelease(ReleaseDto dto) {
        Release rel = releases.findByDiscogsId(dto.id()).orElseGet(Release::new);
        boolean isNew = rel.getId() == null;
        rel.setDiscogsId(dto.id());
        rel.setArtist(orDash(dto.artist()));
        rel.setTitle(orDash(dto.title()));
        rel.setYear(parseYear(dto.year()));
        rel.setCountry(dto.country());
        rel.setLabel(dto.label());
        rel.setCatalogNumber(dto.catalogNumber());
        rel.setFormat(dto.format());
        rel.setCoverUrl(dto.coverUrl());
        rel.setCoverThumbUrl(dto.coverThumbUrl());
        if (isNew) {
            rel.setResourceUrl("https://api.discogs.com/releases/" + dto.id());
            appendTracks(rel, dto);
        } else if (rel.getTracks().isEmpty() && dto.tracks() != null
                && !tracks.existsByReleaseId(rel.getId())) {
            // релиз был закэширован без трек-листа (lookup без tracks=1) — досыпаем
            appendTracks(rel, dto);
        }
        return releases.save(rel);
    }

    private static void appendTracks(Release rel, ReleaseDto dto) {
        if (dto.tracks() == null) return;
        for (TrackDto t : dto.tracks()) {
            ReleaseTrack track = new ReleaseTrack();
            track.setRelease(rel);
            track.setPosition(t.position() == null ? "" : t.position());
            track.setTitle(t.title() == null || t.title().isBlank() ? "—" : t.title());
            track.setDuration(t.duration() == null ? "" : t.duration());
            rel.getTracks().add(track);
        }
    }

    /** Все копии с фильтрами по статусу, оцифровке и полке. */
    @Transactional(readOnly = true)
    public List<Copy> list(CopyStatus status, Boolean digitized, String shelf) {
        return copies.findAllWithRelease().stream()
                .filter(c -> status == null || c.getStatus() == status)
                .filter(c -> digitized == null || c.isDigitized() == digitized)
                .filter(c -> shelf == null || shelf.equalsIgnoreCase(c.getShelf()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Copy get(Long id) {
        return copies.findByIdWithRelease(id)
                .orElseThrow(() -> new Exceptions.NotFound("копия не найдена: id=" + id));
    }

    /** Частичное обновление: не-null поля запроса перезаписываются. */
    @Transactional
    public Copy update(Long id, CopyStatus status, String conditionMedia,
                       String conditionSleeve, Boolean digitized, String shelf, String notes,
                       String purchaseDate, String purchasePrice) {
        Copy copy = get(id);
        if (status != null) copy.setStatus(status);
        if (conditionMedia != null) {
            copy.setConditionMedia(validCondition(conditionMedia, "condition_media"));
        }
        if (conditionSleeve != null) {
            copy.setConditionSleeve(validCondition(conditionSleeve, "condition_sleeve"));
        }
        if (digitized != null) {
            copy.setDigitized(digitized);
            if (digitized && copy.getDigitizedAt() == null) {
                copy.setDigitizedAt(Instant.now());
            }
        }
        if (shelf != null) copy.setShelf(shelf);
        if (notes != null) copy.setNotes(notes);
        if (purchaseDate != null) {
            try {
                copy.setPurchaseDate(LocalDate.parse(purchaseDate));
            } catch (DateTimeParseException e) {
                throw new Exceptions.BadRequest("purchase_date: ожидается формат YYYY-MM-DD");
            }
        }
        if (purchasePrice != null) {
            try {
                copy.setPurchasePrice(new BigDecimal(purchasePrice));
            } catch (NumberFormatException e) {
                throw new Exceptions.BadRequest("purchase_price: ожидается число, например 1490.00");
            }
        }
        // триггер в БД перезапишет updated_at при UPDATE, но Hibernate не перечитывает
        // строку — ставим время руками, чтобы ответ был актуальным
        copy.setUpdatedAt(Instant.now());
        return copy;
    }

    @Transactional
    public void delete(Long id) {
        if (!copies.existsById(id)) {
            throw new Exceptions.NotFound("копия не найдена: id=" + id);
        }
        copies.deleteById(id);
    }

    private String validCondition(String v, String field) {
        String up = v.trim().toUpperCase(Locale.ROOT);
        if (!CONDITIONS.contains(up)) {
            throw new Exceptions.BadRequest(field + ": допустимы M, NM, VG+, VG, G+, G, F, P");
        }
        return up;
    }

    private static Integer parseYear(String year) {
        if (year == null || year.isBlank()) return null;
        try {
            return Integer.parseInt(year.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String orDash(String s) { return s == null || s.isBlank() ? "—" : s; }
}
