package com.colecturia.backend.service;

import com.colecturia.backend.dto.CobroRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.*;

class IdempotenciaCobroServiceTests {
    private final IdempotenciaCobroService service = new IdempotenciaCobroService(null, JsonMapper.builder().build());

    @Test
    void samePaymentHasSameHashDespiteAmountScaleOrderAndReferenceWhitespace() {
        CobroRequest request = request();
        String original = service.huella(request);
        request.setImporte(new BigDecimal("13.5"));
        request.setReferenciaPago("  REF-01  ");
        request.setObligacionesIds(List.of(request.getObligacionesIds().get(1), request.getObligacionesIds().get(0)));
        assertThat(service.huella(request)).isEqualTo(original).matches("[0-9a-f]{64}");
    }

    @Test
    void changedAmountPersonTurnMethodReferenceOrObligationsChangesHash() {
        CobroRequest request = request();
        String original = service.huella(request);
        BigDecimal amount = request.getImporte();
        request.setImporte(new BigDecimal("13.51"));
        assertThat(service.huella(request)).isNotEqualTo(original);
        request.setImporte(amount);
        UUID person = request.getPersonaId();
        request.setPersonaId(UUID.randomUUID());
        assertThat(service.huella(request)).isNotEqualTo(original);
        request.setPersonaId(person);
        UUID turn = request.getTurnoCajaId();
        request.setTurnoCajaId(UUID.randomUUID());
        assertThat(service.huella(request)).isNotEqualTo(original);
        request.setTurnoCajaId(turn);
        request.setMedioPago("TARJETA");
        assertThat(service.huella(request)).isNotEqualTo(original);
        request.setMedioPago("CHEQUE");
        request.setReferenciaPago("REF-02");
        assertThat(service.huella(request)).isNotEqualTo(original);
        request.setReferenciaPago("REF-01");
        request.setObligacionesIds(List.of(UUID.randomUUID()));
        assertThat(service.huella(request)).isNotEqualTo(original);
    }

    private CobroRequest request() {
        CobroRequest r = new CobroRequest();
        r.setPersonaId(UUID.randomUUID());
        r.setTurnoCajaId(UUID.randomUUID());
        r.setImporte(new BigDecimal("13.50"));
        r.setMedioPago("CHEQUE");
        r.setReferenciaPago("REF-01");
        r.setObligacionesIds(List.of(UUID.randomUUID(), UUID.randomUUID()));
        return r;
    }
}
