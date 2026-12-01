package com.saverio.wesportbackend.service;

import com.saverio.wesportbackend.model.AppUser;
import com.saverio.wesportbackend.model.Event;
import com.saverio.wesportbackend.model.EventParticipant;
import com.saverio.wesportbackend.model.EventStatus;
import com.saverio.wesportbackend.repository.EventParticipantRepository;
import com.saverio.wesportbackend.repository.EventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    private static final long EVENT_ID = 42L;
    private static final int CAPACITY = 3;

    @Mock private EventRepository events;
    @Mock private EventParticipantRepository participants;
    @Mock private AuthFacade auth;
    @Mock private Jwt jwt;
    @InjectMocks private EventService service;

    private final AppUser user = AppUser.builder()
            .id(UUID.fromString("00000000-0000-0000-0000-000000000001"))
            .build();

    private final Event event = Event.builder()
            .id(EVENT_ID)
            .maxParticipants(CAPACITY)
            .status(EventStatus.OPEN)
            .build();

    @BeforeEach
    void authenticateUser() {
        when(auth.currentUser(jwt)).thenReturn(user);
    }

    @Test
    void joinUsesDefaultRoleAndKeepsEventOpenWhenSpotsRemain() {
        when(events.findByIdForUpdate(EVENT_ID)).thenReturn(Optional.of(event));
        when(participants.countByEvent_Id(EVENT_ID)).thenReturn(1L);

        Event result = service.join(EVENT_ID, " ", jwt);

        var captured = ArgumentCaptor.forClass(EventParticipant.class);
        verify(participants).save(captured.capture());
        var participant = captured.getValue();
        assertSame(event, participant.getEvent());
        assertSame(user, participant.getUser());
        assertEquals("Giocatore", participant.getRoleName());
        assertFalse(participant.isPaid());
        assertEquals(EventStatus.OPEN, result.getStatus());
    }

    @Test
    void joinMarksEventFullWhenLastSpotIsTaken() {
        when(events.findByIdForUpdate(EVENT_ID)).thenReturn(Optional.of(event));
        when(participants.countByEvent_Id(EVENT_ID)).thenReturn(CAPACITY - 1L);

        assertEquals(EventStatus.FULL, service.join(EVENT_ID, "Portiere", jwt).getStatus());
        verify(participants).save(any(EventParticipant.class));
    }

    @Test
    void joinRejectsDuplicateParticipation() {
        when(events.findByIdForUpdate(EVENT_ID)).thenReturn(Optional.of(event));
        when(participants.existsByEvent_IdAndUser_Id(EVENT_ID, user.getId())).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.join(EVENT_ID, null, jwt));
        verify(participants, never()).save(any(EventParticipant.class));
    }

    @Test
    void joinRejectsEventAtCapacity() {
        when(events.findByIdForUpdate(EVENT_ID)).thenReturn(Optional.of(event));
        when(participants.countByEvent_Id(EVENT_ID)).thenReturn((long) CAPACITY);

        assertThrows(IllegalStateException.class, () -> service.join(EVENT_ID, null, jwt));
        verify(participants, never()).save(any(EventParticipant.class));
    }

    @Test
    void leaveReopensFullEventWhenSpotBecomesAvailable() {
        event.setStatus(EventStatus.FULL);
        var participant = EventParticipant.builder().event(event).user(user).build();
        when(events.findById(EVENT_ID)).thenReturn(Optional.of(event));
        when(participants.findByEvent_IdAndUser_Id(EVENT_ID, user.getId()))
                .thenReturn(Optional.of(participant));
        when(participants.countByEvent_Id(EVENT_ID)).thenReturn(CAPACITY - 1L);

        assertEquals(EventStatus.OPEN, service.leave(EVENT_ID, jwt).getStatus());
        verify(participants).delete(participant);
    }
}
