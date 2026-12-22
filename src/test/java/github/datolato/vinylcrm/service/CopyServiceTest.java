package github.datolato.vinylcrm.service;

import github.datolato.vinylcrm.domain.Copy;
import github.datolato.vinylcrm.domain.CopyStatus;
import github.datolato.vinylcrm.domain.Release;
import github.datolato.vinylcrm.domain.User;
import github.datolato.vinylcrm.repository.CopyRepository;
import github.datolato.vinylcrm.repository.ReleaseRepository;
import github.datolato.vinylcrm.repository.ReleaseTrackRepository;
import github.datolato.vinylcrm.repository.UserRepository;
import github.datolato.vinylcrm.service.LookupClient.ReleaseDto;
import github.datolato.vinylcrm.service.LookupClient.ReleaseInfo;
import github.datolato.vinylcrm.service.LookupClient.TrackDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CopyServiceTest {

    private static final long USER_ID = 1L;

    @Mock CopyRepository copies;
    @Mock ReleaseRepository releases;
    @Mock ReleaseTrackRepository trackRepo;
    @Mock LookupClient lookup;
    @Mock UserRepository users;
    @Mock SocialService social;
    CopyService service;

    @BeforeEach
    void setUp() {
        service = new CopyService(copies, releases, trackRepo, lookup, users, social);
    }

    private static User owner(long id) {
        User user = new User();
        user.setUsername("owner");
        org.springframework.test.util.ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private ReleaseDto dto() {
        return new ReleaseDto(23490593L, "Toto IV", "Toto", "2022", "US",
                "Vinyl, LP, Album", "Red", "Columbia", "19075801121",
                "https://i.discogs.com/cover.jpg", "https://i.discogs.com/thumb.jpg",
                List.of(new TrackDto("A1", "Rosanna", "5:32"),
                        new TrackDto("B5", "Africa", "4:55")));
    }

    @Test
    void addCopyHappyPath() {
        when(lookup.lookup("19075801121"))
                .thenReturn(Optional.of(new ReleaseInfo("19075801121", dto())));
        when(releases.findByDiscogsId(23490593L)).thenReturn(Optional.empty());
        when(releases.save(any(Release.class))).thenAnswer(inv -> {
            Release r = inv.getArgument(0);
            ReflectionTestUtils.setField(r, "id", 1L);
            return r;
        });
        when(copies.save(any(Copy.class))).thenAnswer(inv -> {
            Copy c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", 10L);
            return c;
        });

        Copy copy = service.add(USER_ID, "19-0758-01121");

        assertThat(copy.getBarcode()).isEqualTo("19075801121");
        assertThat(copy.getRelease().getArtist()).isEqualTo("Toto");
        assertThat(copy.getRelease().getCountry()).isEqualTo("US");
        assertThat(copy.getRelease().getFormat()).isEqualTo("Vinyl, LP, Album");
        assertThat(copy.getRelease().getColor()).isEqualTo("Red");
        assertThat(copy.getRelease().getTracks()).hasSize(2);
        assertThat(copy.getStatus()).isEqualTo(CopyStatus.owned);
        assertThat(copy.isDigitized()).isFalse();
    }

    @Test
    void addReusesCachedReleaseWithoutDiscogs() {
        Release cached = new Release();
        ReflectionTestUtils.setField(cached, "id", 1L);
        cached.setDiscogsId(23490593L);
        Copy existing = new Copy();
        existing.setRelease(cached);
        existing.setBarcode("19075801121");
        when(copies.findAllWithReleaseByBarcode("19075801121"))
                .thenReturn(List.of(existing));
        when(users.getReferenceById(USER_ID)).thenReturn(owner(USER_ID));
        when(copies.save(any(Copy.class))).thenAnswer(inv -> inv.getArgument(0));

        // дефисы в баркоде нормализуются, кэш по нормализованному виду находится
        Copy copy = service.add(USER_ID, "19-0758-01121");

        assertThat(copy.getRelease().getDiscogsId()).isEqualTo(23490593L);
        verify(lookup, never()).lookup(anyString());
    }

    @Test
    void addUpgradesWantedCopy() {
        Release release = new Release();
        ReflectionTestUtils.setField(release, "id", 1L);
        release.setDiscogsId(23490593L);
        Copy wanted = new Copy();
        wanted.setRelease(release);
        wanted.setStatus(CopyStatus.wanted);
        when(copies.findAllWithReleaseByBarcode("19075801121")).thenReturn(List.of());
        when(lookup.lookup("19075801121"))
                .thenReturn(Optional.of(new ReleaseInfo("19075801121", dto())));
        when(releases.findByDiscogsId(23490593L)).thenReturn(Optional.of(release));
        when(releases.save(any(Release.class))).thenAnswer(inv -> inv.getArgument(0));
        when(copies.findByOwnerReleaseAndStatus(USER_ID, 23490593L, CopyStatus.wanted))
                .thenReturn(Optional.of(wanted));
        when(copies.save(any(Copy.class))).thenAnswer(inv -> inv.getArgument(0));

        Copy copy = service.add(USER_ID, "19075801121");

        assertThat(copy).isSameAs(wanted);
        assertThat(copy.getStatus()).isEqualTo(CopyStatus.owned);
        assertThat(copy.getBarcode()).isEqualTo("19075801121");
    }

    @Test
    void addCopyReleaseNotFound() {
        when(lookup.lookup("074643772810")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.add(USER_ID, "074643772810"))
                .isInstanceOf(Exceptions.ReleaseNotFound.class);
    }

    @Test
    void addCopyEmptyBarcode() {
        assertThatThrownBy(() -> service.add(USER_ID, "  "))
                .isInstanceOf(Exceptions.BadRequest.class);
    }

    @Test
    void updateMarksDigitized() {
        Release rel = new Release();
        rel.setArtist("Toto");
        rel.setTitle("Toto IV");
        Copy copy = new Copy();
        copy.setRelease(rel);
        copy.setUser(owner(USER_ID));
        when(copies.findByIdFull(10L)).thenReturn(Optional.of(copy));

        Copy updated = service.update(USER_ID, 10L, null, null, null, true, "A1", null, null, null, null);

        assertThat(updated.isDigitized()).isTrue();
        assertThat(updated.getDigitizedAt()).isNotNull();
    }

    @Test
    void listFiltersByQuery() {
        Copy totoCopy = new Copy();
        Release toto = new Release();
        toto.setArtist("Toto");
        totoCopy.setRelease(toto);

        when(copies.findAllWithReleaseByUserIdAndQuery(USER_ID, "toto"))
                .thenReturn(List.of(totoCopy));

        assertThat(service.list(USER_ID, null, null, null, " toto ")).containsExactly(totoCopy);
    }

    private static User shelfOwner(long id, boolean isPublic) {
        User user = owner(id);
        user.setPublic(isPublic);
        return user;
    }

    @Test
    void publicShelfReturnsCopiesForPublicUser() {
        when(users.findByUsername("valerey")).thenReturn(Optional.of(
                shelfOwner(USER_ID, true)));
        when(copies.findAllWithReleaseByUserId(USER_ID)).thenReturn(List.of(new Copy()));

        assertThat(service.publicCopies(" valerey ")).hasSize(1);
    }

    @Test
    void publicShelfHiddenForPrivateUser() {
        when(users.findByUsername("valerey")).thenReturn(Optional.of(
                shelfOwner(USER_ID, false)));

        assertThatThrownBy(() -> service.publicCopies("valerey"))
                .isInstanceOf(Exceptions.NotFound.class);
    }

    @Test
    void publicShelfHiddenForMissingUser() {
        when(users.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.publicCopies("ghost"))
                .isInstanceOf(Exceptions.NotFound.class);
    }

    @Test
    void addWantedCreatesCopyWithoutBarcode() {
        Release release = new Release();
        release.setDiscogsId(23490593L);
        when(releases.findByDiscogsId(23490593L)).thenReturn(Optional.of(release));
        when(copies.findByOwnerRelease(USER_ID, 23490593L)).thenReturn(List.of());
        when(users.getReferenceById(USER_ID)).thenReturn(owner(USER_ID));
        when(copies.save(any(Copy.class))).thenAnswer(inv -> inv.getArgument(0));

        Copy wanted = service.addWanted(USER_ID, 23490593L);
        assertThat(wanted.getStatus()).isEqualTo(CopyStatus.wanted);
        assertThat(wanted.getBarcode()).isNull();
        assertThat(wanted.getRelease().getDiscogsId()).isEqualTo(23490593L);
    }

    @Test
    void searchShelvesMapsUsernameAndCount() {
        when(users.searchPublic("toto", PageRequest.of(0, 25)))
                .thenReturn(List.<Object[]>of(new Object[]{"toto_fan", 12L}));

        var shelves = service.searchShelves(" Toto ", null);

        assertThat(shelves).hasSize(1);
        assertThat(shelves.get(0).username()).isEqualTo("toto_fan");
        assertThat(shelves.get(0).copies()).isEqualTo(12L);
    }

    @Test
    void searchShelvesExcludesCurrentUser() {
        when(users.searchPublicExcluding("toto", "valeriy", PageRequest.of(0, 25)))
                .thenReturn(List.<Object[]>of(new Object[]{"toto_fan", 12L}));

        var shelves = service.searchShelves(" Toto ", "valeriy");

        assertThat(shelves).hasSize(1);
        assertThat(shelves.get(0).username()).isEqualTo("toto_fan");
    }

    @Test
    void searchShelvesWithoutExcludeUsesPlainSearch() {
        when(users.searchPublic("", PageRequest.of(0, 25)))
                .thenReturn(List.<Object[]>of());

        assertThat(service.searchShelves(null, null)).isEmpty();
        verify(users).searchPublic("", PageRequest.of(0, 25));
    }

    @Test
    void addWantedCopiesKnownBarcode() {
        Release release = new Release();
        release.setDiscogsId(23490593L);
        Copy scanned = new Copy();
        scanned.setBarcode("19075801121");
        when(releases.findByDiscogsId(23490593L)).thenReturn(Optional.of(release));
        when(copies.findByOwnerRelease(USER_ID, 23490593L)).thenReturn(List.of());
        when(copies.findAllByReleaseDiscogsIdWithBarcode(23490593L))
                .thenReturn(List.of(scanned));
        when(users.getReferenceById(USER_ID)).thenReturn(owner(USER_ID));
        when(copies.save(any(Copy.class))).thenAnswer(inv -> inv.getArgument(0));

        Copy wanted = service.addWanted(USER_ID, 23490593L);

        assertThat(wanted.getBarcode()).isEqualTo("19075801121");
    }

    @Test
    void addWantedReturnsExistingOwnedCopy() {
        Release release = new Release();
        release.setDiscogsId(23490593L);
        Copy owned = new Copy();
        owned.setRelease(release);
        owned.setStatus(CopyStatus.owned);
        owned.setUser(owner(USER_ID));
        when(copies.findByOwnerRelease(USER_ID, 23490593L)).thenReturn(List.of(owned));

        Copy result = service.addWanted(USER_ID, 23490593L);

        assertThat(result.getStatus()).isEqualTo(CopyStatus.owned);
        // Новая wanted-запись не создаётся: сохранение не вызывалось вовсе.
        verify(copies, never()).save(any(Copy.class));
        // и в ленту ничего не уходит: релиз и так был в коллекции.
        verify(social, never()).record(any(), anyString(), any());
    }

    @Test
    void addWantedRecordsWantedEvent() {
        Release release = new Release();
        release.setDiscogsId(23490593L);
        when(copies.findByOwnerRelease(USER_ID, 23490593L)).thenReturn(List.of());
        when(releases.findByDiscogsId(23490593L)).thenReturn(Optional.of(release));
        when(copies.findByOwnerReleaseAndStatus(USER_ID, 23490593L, CopyStatus.wanted))
                .thenReturn(Optional.empty());
        when(copies.findAllByReleaseDiscogsIdWithBarcode(23490593L))
                .thenReturn(List.of());
        when(users.getReferenceById(USER_ID)).thenReturn(owner(USER_ID));
        when(copies.save(any(Copy.class))).thenAnswer(inv -> inv.getArgument(0));

        service.addWanted(USER_ID, 23490593L);

        verify(social).record(USER_ID, "WANTED", 23490593L);
    }

    @Test
    void addWantedBarcodeStaysEmptyWhenUnknown() {
        Release release = new Release();
        release.setDiscogsId(23490593L);
        when(releases.findByDiscogsId(23490593L)).thenReturn(Optional.of(release));
        when(copies.findByOwnerRelease(USER_ID, 23490593L)).thenReturn(List.of());
        when(copies.findAllByReleaseDiscogsIdWithBarcode(23490593L))
                .thenReturn(List.of());
        when(users.getReferenceById(USER_ID)).thenReturn(owner(USER_ID));
        when(copies.save(any(Copy.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.addWanted(USER_ID, 23490593L).getBarcode()).isNull();
    }

    @Test
    void updateFillsBarcodeFromCacheOnManualUpgrade() {
        Release rel = new Release();
        rel.setDiscogsId(23490593L);
        Copy copy = new Copy();
        copy.setRelease(rel);
        copy.setStatus(CopyStatus.wanted);
        copy.setUser(owner(USER_ID));
        Copy scanned = new Copy();
        scanned.setBarcode("19075801121");
        when(copies.findByIdFull(10L)).thenReturn(Optional.of(copy));
        when(copies.findAllByReleaseDiscogsIdWithBarcode(23490593L))
                .thenReturn(List.of(scanned));

        Copy updated = service.update(USER_ID, 10L, CopyStatus.owned,
                null, null, null, null, null, null, null, null);

        assertThat(updated.getStatus()).isEqualTo(CopyStatus.owned);
        assertThat(updated.getBarcode()).isEqualTo("19075801121");
    }

    @Test
    void addWantedReturnsExistingCopy() {
        Release release = new Release();
        release.setDiscogsId(23490593L);
        Copy existing = new Copy();
        existing.setRelease(release);
        existing.setStatus(CopyStatus.wanted);
        when(releases.findByDiscogsId(23490593L)).thenReturn(Optional.of(release));
        when(copies.findByOwnerReleaseAndStatus(USER_ID, 23490593L, CopyStatus.wanted))
                .thenReturn(Optional.of(existing));

        assertThat(service.addWanted(USER_ID, 23490593L)).isSameAs(existing);
        verify(copies, never()).save(any());
    }

    @Test
    void updateInvalidCondition() {
        Copy copy = new Copy();
        copy.setRelease(new Release());
        copy.setUser(owner(USER_ID));
        when(copies.findByIdFull(10L)).thenReturn(Optional.of(copy));

        assertThatThrownBy(() -> service.update(USER_ID, 10L, null, "VGX", null, null, null, null, null, null, null))
                .isInstanceOf(Exceptions.BadRequest.class);
    }

    @Test
    void getForeignCopyReturns404() {
        Copy copy = new Copy();
        copy.setRelease(new Release());
        copy.setUser(owner(99L));
        when(copies.findByIdFull(10L)).thenReturn(Optional.of(copy));

        assertThatThrownBy(() -> service.get(USER_ID, 10L))
                .isInstanceOf(Exceptions.NotFound.class);
    }

    @Test
    void getOrphanCopyReturns404() {
        Copy copy = new Copy();
        copy.setRelease(new Release());
        when(copies.findByIdFull(10L)).thenReturn(Optional.of(copy));

        assertThatThrownBy(() -> service.get(USER_ID, 10L))
                .isInstanceOf(Exceptions.NotFound.class);
    }
}
