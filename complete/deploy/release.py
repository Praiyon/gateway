#!/usr/bin/env python3
"""Releases the version that deploy.py uploaded. Runs on the server, in the gateway folder.

    ./release.py start     start the uploaded version in the idle slot and wait until it is healthy
    ./release.py switch    send traffic to it, then stop the old slot

Until "switch", users are still served by the old version, so "start" is always safe.
"""
import os
import pathlib
import subprocess
import sys
import time

os.chdir(pathlib.Path(__file__).resolve().parent)
live = pathlib.Path("live-slot").read_text().strip() if pathlib.Path("live-slot").exists() else ""
new = "green" if live == "blue" else "blue"


def sh(command, check=True):
    return subprocess.run(command, shell=True, check=check, text=True, stdout=subprocess.PIPE).stdout


def healthy():
    # Asked from inside the compose network, because the slots publish no port.
    return '"status":"UP"' in sh(f"docker compose exec -T db wget -qO- http://app-{new}:8080/actuator/health 2>/dev/null", check=False)


if sys.argv[1:] == ["start"]:
    print(f"Starting {new}" + (f" next to {live}" if live else ""), flush=True)
    if not live:
        sh("docker compose up -d --wait db")   # first deploy: make sure the database is running
    # --no-deps: starting the new slot must never touch the database or the live slot.
    sh(f"docker compose up -d --build --no-deps app-{new}")
    give_up = time.monotonic() + 120
    while not healthy():
        if time.monotonic() > give_up:
            sh(f"docker compose stop app-{new}")
            sys.exit(f"{new} never became healthy, so it was stopped. Nothing was switched.")
        time.sleep(2)
    print(f"{new} is healthy." + (f" {live} is still live." if live else ""))

elif sys.argv[1:] == ["switch"]:
    if not healthy():
        sys.exit(f"{new} is not healthy, so nothing was switched. Run ./release.py start first.")
    # Point the proxy at the new slot. Requests in progress finish on the old slot.
    sh(f"printf ':80 {{\\n\\treverse_proxy app-{new}:8080\\n\\theader X-Slot {new}\\n}}\\n' > caddy/Caddyfile")
    if live:
        sh("docker compose exec -T proxy caddy reload --config /etc/caddy/Caddyfile")
    else:
        # First deploy: the proxy takes the port over from the old single app container.
        sh("docker compose up -d --no-deps --remove-orphans proxy")
    pathlib.Path("live-slot").write_text(new + "\n")
    if live:
        sh(f"docker compose stop app-{live}")
    print(f"Live: {new}")

else:
    sys.exit(__doc__)
