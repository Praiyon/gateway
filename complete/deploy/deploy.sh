#!/bin/sh
# Builds the jar locally and (re)deploys it to a server prepared by lightsail-init.sh.
#   deploy/deploy.sh <instance-ip> [path-to-ssh-key.pem]
set -eu

HOST=${1:?usage: deploy/deploy.sh <instance-ip> [path-to-ssh-key.pem]}
KEY=${2:-}
REMOTE="ubuntu@$HOST"

cd "$(dirname "$0")/.."
./mvnw -q -DskipTests clean package

ssh ${KEY:+-i "$KEY"} "$REMOTE" 'mkdir -p gateway'
scp ${KEY:+-i "$KEY"} deploy/Dockerfile deploy/compose.yaml "$REMOTE:gateway/"
scp ${KEY:+-i "$KEY"} target/gateway-*.jar "$REMOTE:gateway/app.jar"

# Secrets are generated on the server on the first deploy and never leave it.
ssh ${KEY:+-i "$KEY"} "$REMOTE" '
  set -eu
  cd gateway
  if [ ! -f .env ]; then
    (umask 077; printf "DB_PASSWORD=%s\nJWT_SECRET=%s\n" \
      "$(openssl rand -hex 24)" "$(openssl rand -hex 48)" > .env)
  fi
  docker compose up -d --build
  docker compose ps
'
echo "Deployed: http://$HOST/"
