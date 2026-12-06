# Zero-downtime deployment: spec

Status: **proposed, not built.** The "Current deployment" section describes what is running
today; everything after it is the target.

## Goal

A deploy of a new app version must not cause any client request to fail or to wait
noticeably, and a bad version must never receive traffic. Rolling back to the previous
version must take seconds and need no rebuild.

Out of scope: unplanned downtime (instance crash, reboot), database backups, HTTPS
(Caddy makes it easy later, but it needs a domain), and running on more than one server.

## Current deployment

- One Lightsail instance (Ubuntu 24.04, 1 GB RAM, 1 GB swap, region `ca-central-1`),
  prepared on first boot by `lightsail-init.sh`.
- `compose.yaml` runs two containers: `app` (Spring Boot, published on host port 80) and
  `db` (PostgreSQL 17, reachable only on the compose network, data in the `db-data` volume).
- `deploy.sh <ip> [key]` builds the jar locally, copies it with `Dockerfile` and
  `compose.yaml` to `~/gateway` on the server, and runs `docker compose up -d --build`.
- Secrets (`DB_PASSWORD`, `JWT_SECRET`) live in `~/gateway/.env` on the server, generated
  on the first deploy.

Why this has downtime: `app` owns host port 80, so the old container must stop before the
new one can start. Requests fail from that moment until the new JVM has booted, connected
to PostgreSQL and started its web server. The length of that gap has not been measured;
the control run below measures it.

## Target deployment

### Components

| Container | Role | Published ports | Memory cap |
|---|---|---|---|
| `proxy` (Caddy) | Owns port 80 and forwards to the live app slot | 80 (later 443) | none (~40 MB) |
| `app-blue` | App slot | none | `-Xmx256m` |
| `app-green` | App slot | none | `-Xmx256m` |
| `db` | PostgreSQL, unchanged | none | none |

Exactly one slot is **live** between deploys; the other is stopped. Both slots run for the
duration of a switch only. Each slot is built from its own jar (`blue/app.jar`,
`green/app.jar`) so the previous version's image stays on the server for rollback.

The heap cap drops from 384 MB to 256 MB so two JVMs fit in 1 GB during the overlap.
The app measured about 240 MB total on the server with the 384 MB cap.

### App changes required

1. **Health endpoint.** Add Spring Boot Actuator and expose only `/actuator/health`,
   permitted without a token. It must report the database as part of its status, so
   "healthy" means "can serve a sign-up".
2. **Version marker.** Every response carries an `X-App-Version` header holding the git
   commit the jar was built from. `deploy.sh` passes the commit in at build time.
3. **Graceful shutdown.** `server.shutdown=graceful` with a 30 second limit, and a
   compose `stop_grace_period` of 40 seconds, so a stopping slot finishes requests that
   are already in progress.

### Deploy sequence

`deploy.sh` performs these steps and stops at the first one that fails:

1. Build the jar locally, stamped with the current git commit.
2. Read the live slot from `~/gateway/live-slot` on the server. The other slot is the
   **target**.
3. Copy the jar to the target slot's directory and build its image. The live slot keeps
   serving.
4. Start the target slot.
5. Poll the target's `/actuator/health` from inside the compose network every 2 seconds.
   It must return `UP` and the expected `X-App-Version` within 120 seconds.
   - On timeout: stop the target slot, print its last 50 log lines, exit non-zero.
     The proxy is never touched, so users never see the failed version.
6. Rewrite the proxy's upstream to the target slot and run `caddy reload`. The reload is
   graceful: new requests go to the target, requests in progress finish on the old slot.
7. Confirm through the public port that responses now carry the new `X-App-Version`.
8. Write the target's name to `~/gateway/live-slot`.
9. Stop the old slot (graceful, step 3 above). Keep its image and jar.

### Rollback

`deploy.sh --rollback <ip> [key]` runs steps 4 to 9 with the previous slot as the target
and no build. It is only valid until the next deploy overwrites that slot.

### Database rule

Both versions use the same PostgreSQL during the overlap, and Hibernate
(`ddl-auto=update`) applies the new version's schema changes when the target slot starts,
while the old version is still serving. Therefore every schema change must be compatible
with the previous version of the code:

- Allowed in one deploy: adding a table, adding a nullable column or one with a default.
- Needs two deploys: renaming or removing a column or table (first stop using it, then
  remove it), adding a NOT NULL column without a default.

A rollback does not undo schema changes.

### One-time cutover

Moving from the current layout to this one changes which container owns port 80, so the
first deploy of this design has one ordinary restart-length outage.

## Verification

"No downtime" is accepted when the run below passes. It is evidence for the deploys
tested, at the load tested; it is not a guarantee for every future deploy.

### Method

A script, `deploy/verify-zero-downtime.sh <ip> [key]`, kept in the repo:

1. Starts the load generator (`deploy/load_test.py`, standard-library Python) on the
   developer machine against the public address. Today it sends the read stream only;
   the write and in-flight streams below still have to be added to it.
2. Waits 15 seconds to establish a baseline.
3. Runs `deploy.sh` with a new commit.
4. Keeps the load running for 30 seconds after the deploy finishes.
5. Evaluates the pass criteria, prints a summary, and exits non-zero on any failure.
6. Deletes the accounts it created.

### Load

| Stream | Rate | Request | Counts as success |
|---|---|---|---|
| Reads | 20 per second | `GET /actuator/health` | 200 with status `UP` |
| Writes | 2 per second | `POST /sign-up/user` with a unique `zdt-<run>-<n>` username | 200 |
| In-flight | One at a time, continuously | A sign-up whose body is uploaded slowly, taking about 20 seconds | 200 |

Every request is logged with its timestamp, status, duration and `X-App-Version`.

### Pass criteria

All must hold:

1. **No failures.** Zero connection errors, zero timeouts and zero responses outside the
   "counts as success" column across all three streams.
2. **No stall.** No read or write takes longer than 1 second. (The in-flight stream is
   exempt; it is slow by design.)
3. **The switch happened during the test.** The log shows the old `X-App-Version`, then
   the new one, and never the old one again after the first new one.
4. **No lost writes.** The set of usernames that received a 200 equals the set of
   `zdt-<run>-*` rows in `application_user`.
5. **Failed deploys are invisible.** A separate run deploys a build that cannot become
   healthy (wrong database password). `deploy.sh` must exit non-zero, and criteria 1 and
   2 must hold with every response carrying the old version.
6. **Rollback is clean.** A separate run performs `--rollback` under the same load and
   meets criteria 1 to 4.

### Control run

Before the new design is deployed, the same script runs once against the current
`deploy.sh`. It is expected to **fail** criterion 1. This shows the test can detect
downtime, and the span of failed requests is the measured baseline to quote instead of
an estimate.

### Not covered

- Schema changes that break the previous version (see the database rule).
- Instance failure, reboot, or running out of memory or disk.
- Behaviour at loads far above the tested rate.
- Clients holding connections open longer than the 40 second shutdown window.

## Open points to settle while building

- Whether the slow-upload request reaches the app as an in-progress request or is
  buffered by the proxy first. If it is buffered, the in-flight stream needs a different
  way to hold a request open across the switch.
- Whether two slots plus PostgreSQL stay out of heavy swap during the overlap on the
  1 GB instance. If not, the options are a lower heap cap or the 2 GB plan.
