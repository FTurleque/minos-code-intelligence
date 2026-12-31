#!/usr/bin/env bash
# Qualifies the minos-explorer service of docker/compose-mcp.connected.yaml on two images that are already built:
# the real Compose file, the managed PostgreSQL and a local-hash index of a fixture. Success (code 0) means that
# every check of scripts/ci/docker_explorer_checks.py passed: it judges, this script starts, observes and cleans.
#
# Usage: qualify-docker-explorer.sh <administration image> <query image> <evidence directory>
#
# The session token and the PostgreSQL password travel through standard input, never through an argument. The
# project, the volumes, the network and the data directory belong to this execution, and are removed whatever its
# end, SIGINT and SIGTERM included. The two images belong to the caller: they are never removed here.
# MINOS_EXPLORER_QUALIFICATION_PREFIX replaces the first part of every Docker name.
set -euo pipefail

if [[ $# -ne 3 ]]; then
  echo "Usage: qualify-docker-explorer.sh <administration image> <query image> <evidence directory>" >&2
  exit 2
fi
ADMIN_IMAGE="$1"
QUERY_IMAGE="$2"
PREFIX="${MINOS_EXPLORER_QUALIFICATION_PREFIX:-minos-docker-explorer-ci}"
if [[ ! "$PREFIX" =~ ^[a-z][a-z0-9-]*$ ]]; then
  echo "MINOS_EXPLORER_QUALIFICATION_PREFIX must be made of lowercase letters, digits and hyphens" >&2
  exit 2
fi
mkdir -p "$3"
EVIDENCE="$(cd "$3" && pwd)"
REPOSITORY="$(git rev-parse --show-toplevel)"
cd "$REPOSITORY"
HEAD_COMMIT="$(git rev-parse HEAD)"
CONNECTED_COMPOSE="docker/compose-mcp.connected.yaml"
FIXTURE="$REPOSITORY/fixtures/typescript/typescript-modules"
CHECKS="scripts/ci/docker_explorer_checks.py"

# A variable of the caller would win over the .env of this execution.
for name in $(compgen -v MINOS_) $(compgen -v COMPOSE_); do
  unset "$name"
done

PROJECT="$PREFIX-${HEAD_COMMIT:0:12}-$$"
POSTGRES_VOLUME="$PROJECT-postgres-data"
COMMAND_LIMIT_SECONDS=300
ADDRESS_LIMIT_SECONDS=120
STEP="preparation"
CREATED=""
WORK_ROOT=""

step() {
  STEP="$1"
  echo "explorer qualification: $STEP"
}

compose() {
  timeout --foreground "$COMMAND_LIMIT_SECONDS" docker compose --project-name "$PROJECT" \
    --project-directory "$WORK_ROOT" --env-file "$ENVIRONMENT_FILE" --file "$CONNECTED_COMPOSE" \
    --profile postgresql --profile explorer "$@"
}

admin_shell() {
  compose run --rm -T --entrypoint sh minos-admin -ec "$1"
}

minos_admin() {
  compose run --rm -T --volume "$FIXTURE:/workspace/projects/typescript-modules:ro" minos-admin "$@" </dev/null
}

journal() {
  compose logs --no-color --no-log-prefix "$1" </dev/null
}

keep_logs() {
  local service
  for service in explorer postgres; do
    journal "minos-$service" 2>&1 \
      | python3 "$CHECKS" keep-log --output "$EVIDENCE/$service.log" --password-file "$PASSWORD_FILE" || true
  done
}

# Every resource carries the name of the project, or its label: nothing else is touched. A list that cannot be read
# fails the whole inventory: it must not pass for an empty one.
remaining() {
  docker ps --all --quiet --filter "label=com.docker.compose.project=$PROJECT" &&
    docker network ls --quiet --filter "label=com.docker.compose.project=$PROJECT" &&
    docker volume ls --quiet --filter "label=com.docker.compose.project=$PROJECT" &&
    docker volume ls --quiet --filter "name=^$POSTGRES_VOLUME\$"
}

remove_resources() {
  local container left
  # The files belong to the user of the images: a container deletes them, the runner could not.
  compose run --rm -T --cap-add DAC_OVERRIDE --entrypoint sh minos-data-bootstrap \
    -ec 'find /var/lib/minos -mindepth 1 -delete' </dev/null >/dev/null 2>&1
  compose down --volumes --remove-orphans --timeout 10 </dev/null >/dev/null 2>&1
  for container in $(docker ps --all --quiet --filter "label=com.docker.compose.project=$PROJECT"); do
    docker rm --force --volumes "$container" >/dev/null 2>&1
  done
  docker volume rm --force "$POSTGRES_VOLUME" >/dev/null 2>&1
  if ! left="$(remaining)" || [[ -n "$left" ]]; then
    echo "explorer qualification: resources of the project $PROJECT may remain: ${left:-not readable}" >&2
    return 1
  fi
}

cleanup() {
  local status=$?
  trap '' INT TERM
  trap - EXIT
  set +e
  if [[ "$status" -ne 0 ]]; then
    echo "explorer qualification FAILED: $STEP" >&2
  fi
  if [[ -n "$CREATED" ]]; then
    [[ "$status" -eq 0 ]] || keep_logs
    remove_resources || status=1
  fi
  if [[ -n "$WORK_ROOT" ]] && ! rm -rf "$WORK_ROOT"; then
    echo "explorer qualification: the work directory could not be removed" >&2
    status=1
  fi
  exit "$status"
}
trap cleanup EXIT
# Bash runs these once the command in progress has ended; every command has a time limit.
trap 'exit 130' INT
trap 'exit 143' TERM

WORK_ROOT="$(umask 077 && mktemp -d)"
DATA_ROOT="$WORK_ROOT/data"
OBSERVATIONS="$WORK_ROOT/observations"
ENVIRONMENT_FILE="$WORK_ROOT/runtime.env"
PASSWORD_FILE="$WORK_ROOT/postgres.password"
mkdir "$DATA_ROOT" "$OBSERVATIONS"
docker image inspect --format '{{.Id}}' "$ADMIN_IMAGE" "$QUERY_IMAGE" >/dev/null
(umask 077 && head -c 24 /dev/urandom | od -An -tx1 | tr -d ' \n' > "$PASSWORD_FILE")
PORT="$(python3 "$CHECKS" free-port | tr -d '\r')"
cat > "$ENVIRONMENT_FILE" <<EOF
MINOS_COMPOSE_PROJECT=$PROJECT
MINOS_CONTAINER_NAME=$PROJECT-mcp
MINOS_IMAGE=$ADMIN_IMAGE
MINOS_QUERY_IMAGE=$QUERY_IMAGE
MINOS_VERSION=ci
MINOS_GIT_COMMIT=$HEAD_COMMIT
MINOS_DATA_DIR=$DATA_ROOT
MINOS_EXPLORER_PORT=$PORT
MINOS_SEMANTIC_PROVIDER=local-hash
MINOS_POSTGRES_PASSWORD_FILE=$DATA_ROOT/secrets/postgres.password
MINOS_POSTGRES_VOLUME=$POSTGRES_VOLUME
MINOS_OLLAMA_VOLUME=$PROJECT-ollama-models
EOF

step "data directory and PostgreSQL configuration"
CREATED=yes
docker volume create --label "io.minos.installation=$PROJECT" "$POSTGRES_VOLUME" >/dev/null
compose run --rm -T minos-data-bootstrap </dev/null
admin_shell 'umask 077; mkdir /var/lib/minos/secrets /var/lib/minos/config; cat > /var/lib/minos/secrets/postgres.password' \
  < "$PASSWORD_FILE"
# The keys docker/scripts/configure-m30-docker-services.ps1 writes. Without this file MINOS uses its local storage.
admin_shell 'umask 077; cat > /var/lib/minos/config/minos.properties' <<'EOF'
minos.storage.backend=postgresql
minos.semantic.provider=local-hash
minos.postgres.managed=true
minos.postgres.url=jdbc:postgresql://minos-postgres:5432/minos
minos.postgres.user=minos
minos.postgres.passwordFile=secrets/postgres.password
minos.postgres.schema=minos
EOF

step "managed PostgreSQL"
compose up --detach --wait --wait-timeout 180 minos-postgres </dev/null

step "import and local-hash index of the fixture"
minos_admin project add /workspace/projects/typescript-modules --name explorer-fixture --format json
minos_admin import-scip explorer-fixture --provider scip-typescript --format json \
  --file /workspace/projects/typescript-modules/.minos-m0/scip-typescript/index.scip
minos_admin ide semantic-index-sync explorer-fixture

step "location of the index"
# A count that cannot be read is an observation: the judgement refuses it and says why.
compose exec -T minos-postgres psql -U minos -d minos -tAc 'SELECT count(*) FROM minos.semantic_documents' \
  </dev/null > "$OBSERVATIONS/postgres-documents.txt" || echo unreadable > "$OBSERVATIONS/postgres-documents.txt"
# The list is read to its end before it is counted: `sh` has no pipefail.
admin_shell 'cd /var/lib/minos; files=""; if [ -d semantic-index ]; then files="$(find semantic-index -type f)"; fi
  if [ -n "$files" ]; then printf "%s\n" "$files" | wc -l; else echo 0; fi' \
  </dev/null > "$OBSERVATIONS/local-index-files.txt" || echo unreadable > "$OBSERVATIONS/local-index-files.txt"
python3 "$CHECKS" index-location --work "$OBSERVATIONS"

step "start of minos-explorer"
compose up --detach minos-explorer </dev/null
DEADLINE=$((SECONDS + ADDRESS_LIMIT_SECONDS))
until journal minos-explorer | python3 "$CHECKS" has-address --port "$PORT"; do
  if ((SECONDS >= DEADLINE)); then
    echo "minos-explorer wrote no address in $ADDRESS_LIMIT_SECONDS seconds" >&2
    exit 1
  fi
  if [[ -z "$(compose ps --status running --quiet minos-explorer)" ]]; then
    echo "minos-explorer stopped before it wrote its address" >&2
    exit 1
  fi
  sleep 1
done

step "reads, refusals and burst"
journal minos-explorer | python3 "$CHECKS" probe --port "$PORT" --work "$OBSERVATIONS"
journal minos-explorer | python3 "$CHECKS" count-refused > "$OBSERVATIONS/refused-before.txt"
python3 "$CHECKS" burst --port "$PORT" --work "$OBSERVATIONS"
journal minos-explorer | python3 "$CHECKS" count-refused > "$OBSERVATIONS/refused-after.txt"

step "configuration applied by Docker"
docker inspect "$(compose ps --quiet minos-explorer)" > "$OBSERVATIONS/explorer-container.json"
docker inspect "$(compose ps --quiet minos-postgres)" > "$OBSERVATIONS/postgres-container.json"

step "judgement"
journal minos-explorer | python3 "$CHECKS" judge --port "$PORT" --work "$OBSERVATIONS" --evidence "$EVIDENCE" \
  --password-file "$PASSWORD_FILE"

step "cleanup"
