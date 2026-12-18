package github.datolato.vinylcrm.service;

import github.datolato.vinylcrm.domain.Copy;
import github.datolato.vinylcrm.domain.CopyStatus;
import github.datolato.vinylcrm.domain.Release;
import github.datolato.vinylcrm.domain.ReleaseTrack;
import github.datolato.vinylcrm.repository.CopyRepository;
import github.datolato.vinylcrm.repository.ReleaseRepository;
import github.datolato.vinylcrm.repository.UserRepository;
import github.datolato.vinylcrm.repository.ReleaseTrackRepository;
import github.datolato.vinylcrm.service.LookupClient.ReleaseDto;
import github.datolato.vinylcrm.service.LookupClient.ReleaseInfo;
import github.datolato.vinylcrm.service.LookupClient.TrackDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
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
    private final UserRepository users;

    public CopyService(CopyRepository copies, ReleaseRepository releases,
                       ReleaseTrackRepository tracks, LookupClient lookup,
                       UserRepository users) {
        this.copies = copies;
        this.releases = releases;
        this.tracks = tracks;
        this.lookup = lookup;
        this.users = users;
    }

    /** Добавляет копию: ищет релиз по баркоду, кэширует его и создаёт экземпляр. */
    @Transactional
    public Copy add(Long ownerId, String rawBarcode) {
        if (rawBarcode == null || rawBarcode.isBlank()) {
            throw new Exceptions.BadRequest("barcode обязателен");
        }
        ReleaseInfo info = lookup.lookup(rawBarcode)
                .orElseThrow(() -> new Exceptions.ReleaseNotFound(
                        "релиз по штрих-коду не найден в Discogs: " + rawBarcode));

        Release release = upsertRelease(info.release());
        Copy copy = new Copy();
        copy.setRelease(release);
        copy.setBarcode(info.barcode());
        // ссылка без обращения к базе: пользователь существует (проверен фильтром JWT)
        copy.setUser(users.getReferenceById(ownerId));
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
        rel.setColor(dto.color());
        rel.setCoverUrl(dto.coverUrl());
        rel.setCoverThumbUrl(dto.coverThumbUrl());
        if (isNew) {
            rel.setResourceUrl("https://api.discogs.com/releases/" + dto.id());
            appendTracks(rel, dto);
        } else if (rel.getTracks().isEmpty() && dto.tracks() != null
                && !tracks.existsByReleaseId(rel.getId())) {
            // Релиз был закэширован без трек-листа (lookup без tracks=1) — досыпаем.
            // Вставка идёт напрямую с ON CONFLICT DO NOTHING: если два одинаковых
            // запроса приходят параллельно (двойная детекция камеры, Enter + клик),
            // второй пропускает уже вставленные строки вместо duplicate key.
            // В rel.getTracks() не пишем — иначе каскад вставит дубли поверх этих.
            insertTracksDirect(rel.getId(), dto);
        }
        return releases.save(rel);
    }

    private static void appendTracks(Release rel, ReleaseDto dto) {
        for (NormalizedTrack nt : normalizeTracks(dto)) {
            ReleaseTrack track = new ReleaseTrack();
            track.setRelease(rel);
            track.setPosition(nt.position());
            track.setTitle(nt.title());
            track.setDuration(nt.duration());
            rel.getTracks().add(track);
        }
    }

    /** Досыпает трек-лист старому релизу напрямую в SQL, мимо каскада (см. insertTrack). */
    private void insertTracksDirect(Long releaseId, ReleaseDto dto) {
        for (NormalizedTrack nt : normalizeTracks(dto)) {
            tracks.insertTrack(releaseId, nt.position(), nt.title(), nt.duration());
        }
    }

    private record NormalizedTrack(String position, String title, String duration) {}

    /**
     * Нормализация трек-листа с дедупликацией позиций.
     * Discogs отдаёт скрытые/index-треки с пустой позицией и иногда дублирующиеся
     * позиции (двойные релизы, одинаковые треки на сторонах). Схема держит
     * UNIQUE (release_id, position), поэтому повторяющиеся позиции получают
     * суффикс: "A1" → "A1-2", "A1-3", пустая → "-2", "-3".
     */
    private static List<NormalizedTrack> normalizeTracks(ReleaseDto dto) {
        if (dto.tracks() == null) return List.of();
        Set<String> seen = new HashSet<>();
        List<NormalizedTrack> out = new ArrayList<>();
        for (TrackDto t : dto.tracks()) {
            String title = t.title() == null || t.title().isBlank() ? "—" : t.title();
            String duration = t.duration() == null ? "" : t.duration();
            String base = t.position() == null ? "" : t.position().trim();
            String pos = base;
            int n = 2;
            while (!seen.add(pos)) {
                pos = base + "-" + n++;
            }
            out.add(new NormalizedTrack(pos, title, duration));
        }
        return out;
    }

    /**
     * Копии с фильтрами. Поиск по артисту идёт по кэшированным релизам в базе
     * (без обращения к Discogs): регистр не важен, совпадение частичное.
     * Остальные фильтры (статус/оцифровка/полка) накладываются поверх.
     */
    @Transactional(readOnly = true)
    public List<Copy> list(Long ownerId, CopyStatus status, Boolean digitized,
                           String shelf, String artist) {
        List<Copy> base = artist == null || artist.isBlank()
                ? copies.findAllWithReleaseByUserId(ownerId)
                : copies.findAllWithReleaseByUserIdAndArtistLikeIgnoreCase(ownerId, artist.trim());
        return base.stream()
                .filter(c -> status == null || c.getStatus() == status)
                .filter(c -> digitized == null || c.isDigitized() == digitized)
                .filter(c -> shelf == null || shelf.equalsIgnoreCase(c.getShelf()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Copy get(Long ownerId, Long id) {
        Copy copy = copies.findByIdFull(id)
                .orElseThrow(() -> new Exceptions.NotFound("копия не найдена: id=" + id));
        // 404 вместо 403: чужие копии не должны существовать для клиента
        if (copy.getUser() == null || copy.getUser().getId() != ownerId) {
            throw new Exceptions.NotFound("копия не найдена: id=" + id);
        }
        return copy;
    }

    /** Частичное обновление: не-null поля запроса перезаписываются. */
    @Transactional
    public Copy update(Long ownerId, Long id, CopyStatus status, String conditionMedia,
                       String conditionSleeve, Boolean digitized, String shelf, String notes,
                       String purchaseDate, String purchasePrice) {
        Copy copy = get(ownerId, id);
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
    public void delete(Long ownerId, Long id) {
        get(ownerId, id); // проверка владения, иначе NotFound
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
