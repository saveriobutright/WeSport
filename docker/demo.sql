\set ON_ERROR_STOP on
BEGIN;

INSERT INTO app_user (id, keycloak_id, display_name, email)
VALUES ('ed169a6d-6d3f-4ca6-9715-5f5ff1aff1d5',
        'wesport-demo-catalog', 'WeSport Demo', 'wesport-demo@example.invalid')
ON CONFLICT (keycloak_id) DO NOTHING;

INSERT INTO sport (name) VALUES ('Calcio a 5'), ('Basket'), ('Padel')
ON CONFLICT DO NOTHING;

INSERT INTO location (name, address)
VALUES ('Campo Demo', 'Torino'), ('Palazzetto Demo', 'Torino'), ('Circolo Demo', 'Torino')
ON CONFLICT DO NOTHING;

WITH demo_events (sport_name, location_name, starts_in, capacity, cost) AS (
    VALUES ('Calcio a 5', 'Campo Demo', INTERVAL '1 day', 1, 0.00),
           ('Basket', 'Palazzetto Demo', INTERVAL '2 days', 10, 25.00),
           ('Padel', 'Circolo Demo', INTERVAL '3 days', 4, 20.00)
)
INSERT INTO event (sport_id, location_id, start_at, max_participants, total_cost, status, organizer_id)
SELECT sport.id, location.id, CURRENT_TIMESTAMP + demo_events.starts_in,
       demo_events.capacity, demo_events.cost, 'OPEN', organizer.id
FROM demo_events
JOIN sport ON lower(sport.name) = lower(demo_events.sport_name)
JOIN location ON lower(location.name) = lower(demo_events.location_name) AND lower(location.address) = 'torino'
CROSS JOIN app_user AS organizer
WHERE organizer.keycloak_id = 'wesport-demo-catalog'
  AND NOT EXISTS (
      SELECT 1
      FROM event
      WHERE event.organizer_id = organizer.id
        AND event.sport_id = sport.id
        AND event.location_id = location.id
        AND event.start_at >= CURRENT_TIMESTAMP
  );

COMMIT;
