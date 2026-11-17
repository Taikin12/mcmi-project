#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
HOST="${MC_MAIN_HOST:-mc}"
CONTAINER="${MC_MAIN_CONTAINER:-mc-backend}"
SERVER_PROPERTIES="${MC_SERVER_PROPERTIES:-/opt/mc/servers/main/server.properties}"
PACK_DIR="${MC_PACK_DIR:-/opt/mc/servers/main/plugins/dynmap/web}"
PACK_NAME="${MC_PACK_NAME:-viewers.zip}"
PACK_URL="${MC_PACK_URL:-http://192.168.100.13:8123/viewers.zip}"
BUILD=1
RESTART=0

usage() {
  cat <<'USAGE'
Usage: scripts/deploy-resourcepack.sh [--no-build] [--restart]

Builds the shared CIF + molecular resource pack, copies it to the Dynmap
web directory, and updates resource-pack / resource-pack-sha1 in the main
server's server.properties.
USAGE
}

for arg in "$@"; do
  case "$arg" in
    --no-build) BUILD=0 ;;
    --restart) RESTART=1 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "unknown option: $arg" >&2; usage >&2; exit 2 ;;
  esac
done

if [ "$BUILD" -eq 1 ]; then
  python3 "$ROOT/resourcepack/build_pack.py"
fi

pack="$ROOT/build/viewers-resourcepack.zip"
if [ ! -f "$pack" ]; then
  echo "no shared pack found; build it first" >&2
  exit 1
fi

scp -q "$pack" "$HOST:$PACK_DIR/$PACK_NAME"
sha1="$(ssh "$HOST" "sha1sum '$PACK_DIR/$PACK_NAME'" | cut -d' ' -f1)"
ssh "$HOST" "sed -i 's|^resource-pack=.*|resource-pack=$PACK_URL|; s|^resource-pack-sha1=.*|resource-pack-sha1=$sha1|' '$SERVER_PROPERTIES'"
ssh "$HOST" "chown 999:991 '$PACK_DIR/$PACK_NAME' 2>/dev/null || true"
echo "updated $PACK_URL (sha1 $sha1)"

if [ "$RESTART" -eq 1 ]; then
  ssh "$HOST" "docker restart '$CONTAINER' >/dev/null"
  echo "restarting $CONTAINER on $HOST ..."
  started="$(ssh "$HOST" "docker inspect --format '{{.State.StartedAt}}' '$CONTAINER'")"
  for _ in $(seq 1 90); do
    if ssh "$HOST" "docker logs --since '$started' '$CONTAINER' 2>&1 | grep -q 'Done ('"; then
      break
    fi
    sleep 2
  done
  echo "done ($CONTAINER restarted)."
else
  echo "restart $CONTAINER to apply the new resource-pack URL/hash."
fi
