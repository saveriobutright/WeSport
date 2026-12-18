BEGIN;
DO $$ BEGIN
    IF current_database() <> 'wesport_bench' OR EXISTS (SELECT FROM event)
    THEN RAISE EXCEPTION 'Use a fresh wesport_bench database'; END IF;
END $$;
INSERT INTO app_user VALUES (gen_random_uuid(),'host','host','host@example.invalid'),
                            (gen_random_uuid(),'guest','guest','guest@example.invalid');
INSERT INTO event(sport_id,location_id,start_at,max_participants,total_cost,status,organizer_id)
SELECT 1,1,now()+interval '1 day',10,10,'OPEN',id
FROM app_user CROSS JOIN generate_series(1,100) WHERE keycloak_id='host';
INSERT INTO event_participant(id,event_id,user_id,role_name,paid)
SELECT gen_random_uuid(),e.id,u.id,'Player',false FROM event e CROSS JOIN app_user u
WHERE u.keycloak_id='guest' ORDER BY e.id LIMIT 6;
COMMIT;
ANALYZE event;
ANALYZE event_participant;
