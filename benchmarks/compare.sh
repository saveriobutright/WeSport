#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
work=$(mktemp -d)
pid=""
cleanup() {
  if [[ -n "$pid" ]]; then kill "$pid" 2>/dev/null || true; fi
  docker stop "$db" >/dev/null || true
}
db=$(docker run --rm -d -p 127.0.0.1::5432 -e POSTGRES_DB=wesport_bench -e POSTGRES_PASSWORD=benchmark postgres:15.12)
trap cleanup EXIT
export SPRING_DATASOURCE_URL="jdbc:postgresql://127.0.0.1:$(docker port "$db" 5432/tcp | cut -d: -f2)/wesport_bench"
export SPRING_DATASOURCE_USERNAME=postgres SPRING_DATASOURCE_PASSWORD=benchmark
export SERVER_PORT=18481 SERVER_ADDRESS=127.0.0.1
git archive 21ddd81c5f2dd54ef0a98f19495a037ce32e20f6 | tar -x -C "$work"
echo "Measurements and server logs: $work"
for variant in before after; do
  root="$PWD"
  if [[ "$variant" == before ]]; then root="$work"; fi
  (cd "$root/backend/wesport-backend" && mvn -B -q -DskipTests clean package)
  jars=("$root/backend/wesport-backend/target/"*.jar)
  java -jar "${jars[0]}" >"$work/$variant.log" 2>&1 &
  pid=$!
  for _ in {1..120}; do
    kill -0 "$pid" || { tail -60 "$work/$variant.log"; exit 1; }
    if curl -fs "http://127.0.0.1:18481/api/public/events" >/dev/null; then break; fi
    sleep 1
  done
  kill -0 "$pid"
  curl -fsS "http://127.0.0.1:18481/api/public/events" >/dev/null
  if [[ "$variant" == before ]]; then
    docker exec -i "$db" psql -v ON_ERROR_STOP=1 -U postgres -d wesport_bench < benchmarks/seed.sql
  fi
  docker exec "$db" psql -U postgres -d wesport_bench -c "ANALYZE event"
  echo "$variant"
  python3 benchmarks/measure.py "$work/$variant.csv"
  kill "$pid"
  wait "$pid" || true
  pid=""
done

# Verify the candidate after timing so test fixtures cannot affect the comparison.
(cd backend/wesport-backend && mvn -B test)
