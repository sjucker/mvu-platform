package ch.mvurdorf.platform.events;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static java.util.Objects.requireNonNull;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/secured/event")
public class SecuredEventsEndpoint {

    private final EventsService eventsService;

    @GetMapping
    public ResponseEntity<List<EventAbsenzStatusDto>> getEventAbsenzen(@AuthenticationPrincipal Jwt jwt) {
        log.info("GET /api/secured/event");

        return ResponseEntity.ok(eventsService.findEventAbsenzenForUser(requireNonNull(jwt.getClaimAsString("email"))));
    }

    @PutMapping("/{eventId}")
    public ResponseEntity<Void> updateEventAbsenzStatus(@AuthenticationPrincipal Jwt jwt,
                                                        @PathVariable Long eventId,
                                                        @RequestBody EventAbsenzStatusDto body) {
        log.info("PUT /api/secured/event {}", body);

        eventsService.updateEventAbsenzenForUser(requireNonNull(jwt.getClaimAsString("email")), eventId, body);
        return ResponseEntity.ok().build();
    }

}
