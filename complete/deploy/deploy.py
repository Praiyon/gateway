#!/usr/bin/env python3
"""Deploys the app with no downtime.

    deploy/deploy.py <server> [ssh-key]

Two app slots, blue and green, sit behind a proxy. The new version starts in the idle
slot, the proxy is pointed at it only once it reports healthy, and then the old slot is
stopped. A version that never becomes healthy never receives traffic.

<server> may be local:<folder> to deploy into <folder>/gateway on this machine instead.
"""
import pathlib
import shutil
import subprocess
import sys
import time

PROJECT = pathlib.Path(__file__).resolve().parent.parent
SERVER, KEY = sys.argv[1], sys.argv[2:3]
LOCAL = SERVER.removeprefix("local:") if SERVER.startswith("local:") else None
SSH_OPTIONS = ["-i", *KEY] if KEY else []


def run(command, check=True):
    """Runs a shell command in the server's gateway folder and returns what it printed."""
    command = f"mkdir -p gateway && cd gateway && {command}"
    argv = ["sh", "-c", command] if LOCAL else ["ssh", *SSH_OPTIONS, f"ubuntu@{SERVER}", command]
    return subprocess.run(argv, cwd=LOCAL, check=check, text=True, stdout=subprocess.PIPE).stdout


def upload(source, name):
    if LOCAL:
        shutil.copy(source, f"{LOCAL}/gateway/{name}")
    else:
        subprocess.run(["scp", "-q", *SSH_OPTIONS, str(source), f"ubuntu@{SERVER}:gateway/{name}"], check=True)


# Build the jar and copy it into the slot that is not live.
subprocess.run(["./mvnw", "-q", "-DskipTests", "clean", "package"], cwd=PROJECT, check=True)
if LOCAL:
    pathlib.Path(LOCAL).mkdir(parents=True, exist_ok=True)
live = run("cat live-slot 2>/dev/null || true").strip()
new = "green" if live == "blue" else "blue"
run(f"mkdir -p {new} caddy")
upload(PROJECT / "deploy/compose.yaml", "compose.yaml")
upload(PROJECT / "deploy/Dockerfile", f"{new}/Dockerfile")
upload(next((PROJECT / "target").glob("gateway-*.jar")), f"{new}/app.jar")
# The secrets are created on the server on the first deploy and never leave it.
run('[ -f .env ] || (umask 077; printf "DB_PASSWORD=%s\\nJWT_SECRET=%s\\n" '
    '"$(openssl rand -hex 24)" "$(openssl rand -hex 48)" > .env)')

# Start the new version next to the live one, and wait until it is healthy.
print(f"Starting {new}" + (f" next to {live}" if live else ""), flush=True)
if not live:
    run("docker compose up -d --wait db")   # first deploy: make sure the database is running
# --no-deps: starting the new slot must never touch the database or the live slot.
run(f"docker compose up -d --build --no-deps app-{new}")
give_up = time.monotonic() + 120
while '"status":"UP"' not in run(f"docker compose exec -T db wget -qO- http://app-{new}:8080/actuator/health 2>/dev/null", check=False):
    if time.monotonic() > give_up:
        run(f"docker compose stop app-{new}")
        sys.exit(f"{new} never became healthy, so nothing was switched.")
    time.sleep(2)

# Point the proxy at it. Requests in progress finish on the old slot.
run(f"printf ':80 {{\\n\\treverse_proxy app-{new}:8080\\n\\theader X-Slot {new}\\n}}\\n' > caddy/Caddyfile")
if live:
    run("docker compose exec -T proxy caddy reload --config /etc/caddy/Caddyfile")
else:
    # First deploy: the proxy takes the port over from the old single app container.
    run("docker compose up -d --no-deps --remove-orphans proxy")
run(f"echo {new} > live-slot")
if live:
    run(f"docker compose stop app-{live}")
print(f"Live: {new}")
