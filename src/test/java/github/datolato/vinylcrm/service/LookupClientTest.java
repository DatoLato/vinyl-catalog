package github.datolato.vinylcrm.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class LookupClientTest {

    private static final String JSON = """
            {"barcode":"19075801121","release":{"id":"23490593","title":"Toto IV","artist":"Toto",
             "year":"2022","country":"US","format":"Vinyl, LP, Album","color":"Red",
             "label":"Columbia","catalog_number":"19075801121",
             "cover_url":"https://i.discogs.com/cover.jpg","cover_thumb_url":"https://i.discogs.com/t.jpg",
             "tracks":[{"position":"A1","title":"Rosanna","duration":"5:32"}]}}
            """;

    private record Pair(LookupClient client, MockRestServiceServer server) {}

    private Pair client() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new Pair(new LookupClient(builder, "http://lookup"), server);
    }

    @Test
    void parsesSnakeCaseResponse() {
        Pair p = client();
        p.server().expect(requestTo(containsString("/api/v1/lookup?barcode=19075801121")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(JSON, MediaType.APPLICATION_JSON));

        Optional<LookupClient.ReleaseInfo> info = p.client().lookup("19075801121");

        assertThat(info).isPresent();
        assertThat(info.get().barcode()).isEqualTo("19075801121");
        assertThat(info.get().release().artist()).isEqualTo("Toto");
        assertThat(info.get().release().catalogNumber()).isEqualTo("19075801121");
        assertThat(info.get().release().color()).isEqualTo("Red");
        assertThat(info.get().release().country()).isEqualTo("US");
        assertThat(info.get().release().format()).isEqualTo("Vinyl, LP, Album");
        assertThat(info.get().release().coverThumbUrl()).isEqualTo("https://i.discogs.com/t.jpg");
        assertThat(info.get().release().tracks().get(0).position()).isEqualTo("A1");
    }

    @Test
    void notFoundReturnsEmpty() {
        Pair p = client();
        p.server().expect(requestTo(containsString("/api/v1/lookup?barcode=074643772810")))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThat(p.client().lookup("074643772810")).isEmpty();
    }

    @Test
    void badBarcodeThrows() {
        Pair p = client();
        p.server().expect(requestTo(containsString("/api/v1/lookup?barcode=abc")))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> p.client().lookup("abc"))
                .isInstanceOf(Exceptions.BadRequest.class);
    }

    @Test
    void upstreamErrorBecomesUnavailable() {
        Pair p = client();
        p.server().expect(requestTo(containsString("/api/v1/lookup?barcode=074643772810")))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> p.client().lookup("074643772810"))
                .isInstanceOf(Exceptions.LookupUnavailable.class);
    }
}
