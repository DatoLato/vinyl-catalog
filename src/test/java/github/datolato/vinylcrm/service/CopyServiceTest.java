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
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CopyServiceTest {

    private static final long USER_ID = 1L;

    @Mock CopyRepository copies;
    @Mock ReleaseRepository releases;
    @Mock ReleaseTrackRepository trackRepo;
    @Mock LookupClient lookup;
    @Mock UserRepository users;
    CopyService service;

    @BeforeEach
    void setUp() {
        service = new CopyService(copies, releases, trackRepo, lookup, users);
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
        when(lookup.lookup("19-0758-01121"))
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

        Copy updated = service.update(USER_ID, 10L, null, null, null, true, "A1", null, null, null);

        assertThat(updated.isDigitized()).isTrue();
        assertThat(updated.getDigitizedAt()).isNotNull();
    }

    @Test
    void listFiltersByArtist() {
        Copy totoCopy = new Copy();
        Release toto = new Release();
        toto.setArtist("Toto");
        totoCopy.setRelease(toto);

        when(copies.findAllWithReleaseByUserIdAndArtistLikeIgnoreCase(USER_ID, "toto"))
                .thenReturn(List.of(totoCopy));

        assertThat(service.list(USER_ID, null, null, null, " toto ")).containsExactly(totoCopy);
    }

    @Test
    void updateInvalidCondition() {
        Copy copy = new Copy();
        copy.setRelease(new Release());
        copy.setUser(owner(USER_ID));
        when(copies.findByIdFull(10L)).thenReturn(Optional.of(copy));

        assertThatThrownBy(() -> service.update(USER_ID, 10L, null, "VGX", null, null, null, null, null, null))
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
