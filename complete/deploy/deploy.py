#!/usr/bin/env python3
"""Deploys the app with no downtime.

    deploy/deploy.py <server> [ssh-key] [--upload-only]

Two app slots, blue and green, sit behind a proxy. This builds the jar and uploads it
into the idle slot, then runs release.py on the server: "start" brings the new version
up next to the live one and waits until it reports healthy, and "switch" points the
proxy at it and stops the old slot. A version that never becomes healthy never receives
traffic.

With --upload-only it stops after the upload, so the two release.py steps can be run by
hand on the server.

<server> may be local:<folder> to deploy into <folder>/gateway on this machine instead.
"""
import pathlib
import shutil
import subprocess
import sys

PROJECT = pathlib.Path(__file__).resolve().parent.parent
ARGS = [a for a in sys.argv[1:] if a != "--upload-only"]
SERVER, KEY = ARGS[0], ARGS[1:2]
LOCAL = SERVER.removeprefix("local:") if SERVER.startswith("local:") else None
SSH_OPTIONS = ["-i", *KEY] if KEY else []


def run(command, capture=True):
    """Runs a shell command in the server's gateway folder and returns what it printed."""
    command = f"mkdir -p gateway && cd gateway && {command}"
    argv = ["sh", "-c", command] if LOCAL else ["ssh", *SSH_OPTIONS, f"ubuntu@{SERVER}", command]
    return subprocess.run(argv, cwd=LOCAL, check=True, text=True, stdout=subprocess.PIPE if capture else None).stdout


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
upload(PROJECT / "deploy/release.py", "release.py")
upload(PROJECT / "deploy/Dockerfile", f"{new}/Dockerfile")
upload(next((PROJECT / "target").glob("gateway-*.jar")), f"{new}/app.jar")
# The secrets are created on the server on the first deploy and never leave it.
run('[ -f .env ] || (umask 077; printf "DB_PASSWORD=%s\\nJWT_SECRET=%s\\n" '
    '"$(openssl rand -hex 24)" "$(openssl rand -hex 48)" > .env)')

if "--upload-only" in sys.argv:
    print(f"Uploaded into {new}. On the server: cd gateway && ./release.py start, then ./release.py switch")
else:
    run("python3 release.py start && python3 release.py switch", capture=False)
