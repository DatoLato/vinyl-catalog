package github.datolato.vinylcrm.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import github.datolato.vinylcrm.delivery.rest.dto.Dtos;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UpdateCopyRequestTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void camelCaseAccepted() throws Exception {
        Dtos.UpdateCopyRequest r = mapper.readValue(
                "{\"conditionMedia\":\"NM\",\"purchasePrice\":\"1490.00\"}",
                Dtos.UpdateCopyRequest.class);
        assertThat(r.conditionMedia()).isEqualTo("NM");
        assertThat(r.purchasePrice()).isEqualTo("1490.00");
    }

    @Test
    void snakeCaseAccepted() throws Exception {
        Dtos.UpdateCopyRequest r = mapper.readValue(
                "{\"condition_media\":\"VG+\",\"purchase_price\":\"900.50\"}",
                Dtos.UpdateCopyRequest.class);
        assertThat(r.conditionMedia()).isEqualTo("VG+");
        assertThat(r.purchasePrice()).isEqualTo("900.50");
    }
}
