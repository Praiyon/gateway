#!/usr/bin/env python3
"""Sends requests to the server at a fixed rate and reports any that fail.

    deploy/load_test.py <host> [--rate 1] [--duration 30] [--path /actuator/health] [--expect 200]
    deploy/load_test.py <host> --signup [--rate 1] [--duration 30]

Requests are sent on schedule whether or not earlier ones have returned, so an outage
shows up as failures rather than as a slower test. Exits non-zero if any request fails.
Ctrl+C stops it early and still prints the summary.
Uses only the standard library.

The default target is the public health check, which returns 200 only when the app is
up and can reach its database.

With --signup every request creates a new account (POST /sign-up/user, expecting 200),
named <prefix>-<n>. The prefix is printed at the end so the accounts can be counted and
deleted in the database afterwards.
"""
import argparse
import http.client
import json
import secrets
import statistics
import sys
import threading
import time
from datetime import datetime


def send(host, path, expect, timeout, results, signup_username=None):
    started = time.monotonic()
    status, slot, error = None, "", ""
    try:
        conn = http.client.HTTPConnection(host, timeout=timeout)
        if signup_username:
            body = json.dumps({"username": signup_username,
                               "password": secrets.token_urlsafe(16),
                               "email": signup_username + "@example.com"})
            conn.request("POST", "/sign-up/user", body, {"Content-Type": "application/json"})
        else:
            conn.request("GET", path)
        response = conn.getresponse()
        response.read()
        status = response.status
        # set by the proxy: which app slot (blue or green) answered
        slot = response.getheader("X-Slot", "")
        conn.close()
    except Exception as e:  # connection refused, reset, timeout, ...
        error = type(e).__name__
    ms = (time.monotonic() - started) * 1000
    ok = status == expect
    results.append((ok, ms))
    print(f"{datetime.now():%H:%M:%S.%f}"[:-3],
          "ok  " if ok else "FAIL", status or error, f"{ms:.0f}ms", slot, flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("host", help="server address, optionally host:port")
    parser.add_argument("--rate", type=float, default=1, help="requests per second (default 1)")
    parser.add_argument("--duration", type=float, default=30, help="seconds to run (default 30)")
    parser.add_argument("--path", default="/actuator/health")
    parser.add_argument("--expect", type=int, default=200, help="status that counts as success")
    parser.add_argument("--signup", action="store_true",
                        help="create a new account per request instead of using --path/--expect")
    parser.add_argument("--timeout", type=float, default=5, help="per-request timeout in seconds")
    args = parser.parse_args()

    prefix = f"loadtest-{secrets.token_hex(3)}"
    expect = 200 if args.signup else args.expect

    results, threads = [], []
    total = int(args.rate * args.duration)
    start = time.monotonic()
    try:
        for n in range(total):
            delay = start + n / args.rate - time.monotonic()
            if delay > 0:
                time.sleep(delay)
            thread = threading.Thread(target=send,
                                      args=(args.host, args.path, expect, args.timeout, results,
                                            f"{prefix}-{n}" if args.signup else None))
            thread.start()
            threads.append(thread)
    except KeyboardInterrupt:
        pass  # Ctrl+C: stop sending and report on what was sent
    for thread in threads:
        thread.join()
    if not results:
        sys.exit(1)

    failed = sum(1 for ok, _ in results if not ok)
    times = sorted(ms for _, ms in results)
    print(f"\nsent {len(results)}, failed {failed}, "
          f"median {statistics.median(times):.0f}ms, slowest {times[-1]:.0f}ms")
    if args.signup:
        print(f"accounts created: {len(results) - failed}, username prefix: {prefix}-")
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
