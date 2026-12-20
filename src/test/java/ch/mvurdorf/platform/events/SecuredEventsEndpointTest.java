package ch.mvurdorf.platform.events;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.LocalDateTime;
import java.util.List;

import static ch.mvurdorf.platform.common.AbsenzState.POSITIVE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SecuredEventsEndpointTest {

    private final EventsService eventsService = mock(EventsService.class);
    private final SecuredEventsEndpoint endpoint = new SecuredEventsEndpoint(eventsService);
    private final Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").claim("email", "anna@example.com").build();
    private final EventAbsenzStatusDto status = new EventAbsenzStatusDto(1L, 2L, "Probe", "", "", POSITIVE, "", "Probe", "Urdorf",
                                                                         LocalDateTime.of(2027, 3, 4, 20, 0),
                                                                         LocalDateTime.of(2027, 3, 4, 22, 0), false);

    @Test
    void getEventAbsenzen() {
        when(eventsService.findEventAbsenzenForUser("anna@example.com")).thenReturn(List.of(status));

        assertThat(endpoint.getEventAbsenzen(jwt).getBody()).containsExactly(status);
    }

    @Test
    void updateEventAbsenzStatus() {
        assertThat(endpoint.updateEventAbsenzStatus(jwt, 2L, status).getStatusCode().is2xxSuccessful()).isTrue();

        verify(eventsService).updateEventAbsenzenForUser("anna@example.com", 2L, status);
    }
}
