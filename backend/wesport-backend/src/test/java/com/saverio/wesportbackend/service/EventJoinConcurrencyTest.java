package com.saverio.wesportbackend.service;

import com.saverio.wesportbackend.model.Event;
import com.saverio.wesportbackend.model.EventStatus;
import com.saverio.wesportbackend.model.Location;
import com.saverio.wesportbackend.model.Sport;
import com.saverio.wesportbackend.repository.AppUserRepository;
import com.saverio.wesportbackend.repository.EventParticipantRepository;
import com.saverio.wesportbackend.repository.EventRepository;
import com.saverio.wesportbackend.repository.LocationRepository;
import com.saverio.wesportbackend.repository.SportRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

@SpringBootTest
class EventJoinConcurrencyTest {

    @Autowired private EventService service;
    @Autowired private AuthFacade auth;
    @Autowired private EventRepository events;
    @Autowired private EventParticipantRepository participants;
    @Autowired private AppUserRepository users;
    @Autowired private SportRepository sports;
    @Autowired private LocationRepository locations;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TransactionTemplate transactions;

    @Test
    void onlyOnePlayerGetsTheLastSpot() throws Exception {
        var prefix = "join-test-" + UUID.randomUUID();
        var organizer = principal(prefix + "-organizer");
        var first = principal(prefix + "-first");
        var second = principal(prefix + "-second");
        var fixture = transactions.execute(status -> {
            var owner = auth.currentUser(organizer);
            var firstUser = auth.currentUser(first);
            var secondUser = auth.currentUser(second);
            var sport = sports.save(Sport.builder().name(prefix).build());
            var location = locations.save(Location.builder().name(prefix).address("Test court").build());
            var event = events.save(Event.builder()
                    .organizer(owner)
                    .sport(sport)
                    .location(location)
                    .startAt(OffsetDateTime.now().plusDays(1))
                    .maxParticipants(1)
                    .totalCost(BigDecimal.ZERO)
                    .status(EventStatus.OPEN)
                    .build());
            return new Fixture(event.getId(), sport.getId(), location.getId(),
                    owner.getId(), firstUser.getId(), secondUser.getId());
        });

        var executor = Executors.newSingleThreadExecutor();
        try {
            assertSummary(fixture.eventId(), 0, "OPEN");
            var secondBackend = new CompletableFuture<Integer>();
            var competingJoin = transactions.execute(status -> {
                assertEquals(EventStatus.FULL, service.join(fixture.eventId(), null, first).getStatus());
                assertEquals(1L, participants.countByEvent_Id(fixture.eventId()));
                // Keep the first join uncommitted until PostgreSQL confirms the second
                // join is waiting on this transaction. A scheduling delay alone is not enough.
                var result = executor.submit(() -> assertThrows(IllegalStateException.class,
                        () -> transactions.executeWithoutResult(secondStatus -> {
                            secondBackend.complete(jdbc.queryForObject("SELECT pg_backend_pid()", Integer.class));
                            service.join(fixture.eventId(), null, second);
                        })));
                awaitBlockedJoin(secondBackend);
                return result;
            });

            assertEquals("Evento al completo", competingJoin.get(10, TimeUnit.SECONDS).getMessage());
            assertEquals(1L, participants.countByEvent_Id(fixture.eventId()));
            assertTrue(participants.existsByEvent_IdAndUser_Id(fixture.eventId(), fixture.firstId()));
            assertFalse(participants.existsByEvent_IdAndUser_Id(fixture.eventId(), fixture.secondId()));
            assertSummary(fixture.eventId(), 1, "FULL");
            assertEquals(EventStatus.FULL, events.findById(fixture.eventId()).orElseThrow().getStatus());
        } finally {
            executor.shutdownNow();
            try {
                assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS), "Competing join did not finish");
            } finally {
                transactions.executeWithoutResult(status -> {
                    events.deleteById(fixture.eventId());
                    events.flush();
                    users.deleteAllById(List.of(fixture.organizerId(), fixture.firstId(), fixture.secondId()));
                    sports.deleteById(fixture.sportId());
                    locations.deleteById(fixture.locationId());
                });
            }
        }
    }

    private void awaitBlockedJoin(CompletableFuture<Integer> backend) {
        try {
            int pid = backend.get(10, TimeUnit.SECONDS);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
            do {
                Boolean blocked = jdbc.queryForObject(
                        "SELECT pg_backend_pid() = ANY(pg_blocking_pids(?))", Boolean.class, pid);
                if (Boolean.TRUE.equals(blocked)) {
                    return;
                }
                Thread.sleep(25);
            } while (System.nanoTime() < deadline);
            fail("PostgreSQL did not report the competing join waiting for the first transaction");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            fail("Interrupted while checking the competing join", error);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException error) {
            fail("The competing join did not obtain a PostgreSQL connection", error);
        }
    }

    private void assertSummary(Long id, int expectedCount, String expectedStatus) {
        var summary = service.publicSummaries().stream()
                .filter(row -> row.id().equals(id)).findFirst().orElseThrow();
        assertEquals(expectedCount, summary.currentParticipants());
        assertEquals(expectedStatus, summary.status());
    }

    private static Jwt principal(String subject) {
        return Jwt.withTokenValue(subject)
                .header("alg", "none")
                .subject(subject)
                .claim("preferred_username", subject)
                .build();
    }

    private record Fixture(Long eventId, Long sportId, Long locationId,
                           UUID organizerId, UUID firstId, UUID secondId) {
    }
}
