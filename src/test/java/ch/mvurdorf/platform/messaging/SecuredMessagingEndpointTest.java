package ch.mvurdorf.platform.messaging;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SecuredMessagingEndpointTest {

    @Test
    void updateToken() {
        var messagingService = mock(MessagingService.class);
        var jwt = Jwt.withTokenValue("token").header("alg", "none").claim("email", "anna@example.com").build();

        var response = new SecuredMessagingEndpoint(messagingService).updateToken(jwt, new TokenUpdateDto("fcm-token"));

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        verify(messagingService).updateToken("anna@example.com", "fcm-token");
    }
}
