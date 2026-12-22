package github.datolato.vinylcrm.service;

import github.datolato.vinylcrm.domain.Copy;
import github.datolato.vinylcrm.domain.Event;
import github.datolato.vinylcrm.domain.CopyStatus;
import github.datolato.vinylcrm.domain.Release;
import github.datolato.vinylcrm.domain.User;
import github.datolato.vinylcrm.domain.ReleaseTrack;
import github.datolato.vinylcrm.repository.CopyRepository;
import github.datolato.vinylcrm.repository.ReleaseRepository;
import github.datolato.vinylcrm.repository.UserRepository;
import github.datolato.vinylcrm.repository.ReleaseTrackRepository;
import github.datolato.vinylcrm.service.LookupClient.ReleaseDto;
import github.datolato.vinylcrm.service.LookupClient.ReleaseInfo;
import github.datolato.vinylcrm.service.LookupClient.TrackDto;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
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
    private final SocialService social;

    public CopyService(CopyRepository copies, ReleaseRepository releases,
                       ReleaseTrackRepository tracks, LookupClient lookup,
                       UserRepository users, SocialService social) {
        this.copies = copies;
        this.releases = releases;
        this.tracks = tracks;
        this.lookup = lookup;
        this.users = users;
        this.social = social;
    }

    /** Добавляет копию: сначала кэш баркодов, потом Discogs; «хочу» при скане апгрейдится. */
    @Transactional
    public Copy add(Long ownerId, String rawBarcode) {
        if (rawBarcode == null || rawBarcode.isBlank()) {
            throw new Exceptions.BadRequest("barcode обязателен");
        }
        String barcode = normalizeBarcode(rawBarcode.trim());

        // 1. Сначала ищем у себя: этот баркод уже видел хоть один пользователь,
        //    релиз уже в кэше — Discogs не дёргаем. Промах — обычный путь в lookup.
        String[] normalizedHolder = { barcode };
        Release release = copies.findAllWithReleaseByBarcode(barcode).stream()
                .map(Copy::getRelease)
                .findFirst()
                .orElseGet(() -> {
                    ReleaseInfo info = lookup.lookup(barcode)
                            .orElseThrow(() -> new Exceptions.ReleaseNotFound(
                                    "релиз по штрих-коду не найден в Discogs: " + barcode));
                    // Баркод от lookup нормализован самим сервисом lookup.
                    normalizedHolder[0] = info.barcode();
                    return upsertRelease(info.release());
                });
        String finalBarcode = normalizedHolder[0];
        // Кэш-путь: релиз из базы, его LAZY-треки ещё не загружены. Читаем их
        // размер внутри транзакции, иначе toFullDto в контроллере упадёт с
        // LazyInitializationException (open-in-view выключен).
        release.getTracks().size();

        // 2. Умное сканирование: если этот релиз «хотится», скан превращает
        //    «хочу» в «в коллекции» и записывает баркод — без второй записи.
        Optional<Copy> wanted = copies.findByOwnerReleaseAndStatus(
                ownerId, release.getDiscogsId(), CopyStatus.wanted);
        if (wanted.isPresent()) {
            Copy w = wanted.get();
            w.setBarcode(finalBarcode);
            w.setStatus(CopyStatus.owned);
            w.setUpdatedAt(Instant.now());
            Copy saved = copies.save(w);
            social.record(ownerId, Event.ADDED, release.getDiscogsId());
            return saved;
        }

        // 3. Иначе — новый экземпляр: несколько копий одного релиза возможны.
        Copy copy = new Copy();
        copy.setRelease(release);
        copy.setBarcode(finalBarcode);
        // ссылка без обращения к базе: пользователь существует (проверен фильтром JWT)
        copy.setUser(users.getReferenceById(ownerId));
        Copy savedNew = copies.save(copy);
        social.record(ownerId, Event.ADDED, release.getDiscogsId());
        return savedNew;
    }

    /** Последний известный баркод издания из кэша копий, если он есть. */
    private Optional<String> knownBarcode(Long discogsId) {
        return copies.findAllByReleaseDiscogsIdWithBarcode(discogsId).stream()
                .map(Copy::getBarcode)
                .findFirst();
    }

    /** Убирает дефисы и прочий мусор: «19-0758-01121» и «19075801121» — одно и то же. */
    private static String normalizeBarcode(String raw) {
        return raw == null ? "" : raw.replaceAll("[^0-9A-Za-z]", "");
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
                           String shelf, String q) {
        List<Copy> base = q == null || q.isBlank()
                ? copies.findAllWithReleaseByUserId(ownerId)
                : copies.findAllWithReleaseByUserIdAndQuery(ownerId, q.trim());
        return base.stream()
                .filter(c -> status == null || c.getStatus() == status)
                .filter(c -> digitized == null || c.isDigitized() == digitized)
                .filter(c -> shelf == null || shelf.equalsIgnoreCase(c.getShelf()))
                .toList();
    }

    /**
     * Публичная полка: копии пользователя по имени. Закрытые и несуществующие
     * полки выглядят одинаково — NotFound, чтобы не раскрывать существование.
     */
    @Transactional(readOnly = true)
    public List<Copy> publicCopies(String username) {
        User user = users.findByUsername(username == null ? "" : username.trim())
                .orElseThrow(() -> new Exceptions.NotFound("полка не найдена: " + username));
        if (!user.isPublic()) {
            throw new Exceptions.NotFound("полка не найдена: " + username);
        }
        return copies.findAllWithReleaseByUserId(user.getId());
    }

    /**
     * «Хочу» без сканирования: релиз уже в кэше (пришёл с чужой полки),
     * баркода нет — он появится, когда пластинка будет найдена в реале.
     * Повторное «хочу» того же релиза возвращает существующую запись.
     */
    @Transactional
    /** Строка каталога публичных полок: имя пользователя и размер коллекции. */
    public record ShelfPreview(String username, long copies) {}

    /** Каталог публичных полок для вкладки «Поиск»; своя полка исключается. */
    public List<ShelfPreview> searchShelves(String q, String excludeUsername) {
        String query = (q == null) ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<Object[]> rows = (excludeUsername == null)
                ? users.searchPublic(query, PageRequest.of(0, 25))
                : users.searchPublicExcluding(query, excludeUsername, PageRequest.of(0, 25));
        return rows.stream()
                .map(row -> new ShelfPreview((String) row[0], (Long) row[1]))
                .toList();
    }

    public Copy addWanted(Long ownerId, Long discogsId) {
        if (discogsId == null) {
            throw new Exceptions.BadRequest("discogs_id обязателен");
        }
        // Релиз уже есть у владельца (owned, wanted, for_sale)? Возвращаем
        // существующую копию: «хочу» идемпотентна и не плодит дубликаты.
        List<Copy> existing = copies.findByOwnerRelease(ownerId, discogsId);
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        Release release = releases.findByDiscogsId(discogsId)
                .orElseThrow(() -> new Exceptions.NotFound(
                        "релиз не найден в кэше: discogs_id=" + discogsId));
        return copies.findByOwnerReleaseAndStatus(ownerId, discogsId, CopyStatus.wanted)
                .orElseGet(() -> {
                    Copy copy = new Copy();
                    copy.setRelease(release);
                    copy.setStatus(CopyStatus.wanted);
                    // Баркод этого издания уже сканировал хоть кто-то? Тогда
                    // «хочу» сразу с баркодом — скан потом не обязателен.
                    copy.setBarcode(knownBarcode(discogsId).orElse(null));
                    copy.setUser(users.getReferenceById(ownerId));
                    Copy saved = copies.save(copy);
                    social.record(ownerId, Event.WANTED, discogsId);
                    return saved;
                });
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
                       String purchaseDate, String purchasePrice, String barcode) {
        Copy copy = get(ownerId, id);
        CopyStatus oldStatus = copy.getStatus();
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
        if (barcode != null) {
            String b = barcode.trim();
            copy.setBarcode(b.isEmpty() ? null : b);
        }
        // wanted -> owned (в т.ч. ручной без скана): в ленту подписчиков
        // уходит событие «добавил в коллекцию».
        if (copy.getStatus() == CopyStatus.owned
                && oldStatus != null && oldStatus == CopyStatus.wanted
                && copy.getRelease() != null) {
            social.record(ownerId, Event.ADDED, copy.getRelease().getDiscogsId());
        }

        // Ручной wanted -> owned без скана: баркод дополняем из кэша, если
        // это издание уже сканировал хоть один пользователь.
        if (copy.getBarcode() == null && copy.getStatus() == CopyStatus.owned
                && copy.getRelease() != null) {
            copy.setBarcode(knownBarcode(copy.getRelease().getDiscogsId()).orElse(null));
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
