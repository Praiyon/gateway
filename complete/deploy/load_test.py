#!/usr/bin/env python3
"""Sends requests to the server at a fixed rate and reports any that fail.

    deploy/load_test.py <host> [--rate 1] [--duration 30] [--path /actuator/health] [--expect 200]
    deploy/load_test.py <host> --signup [--rate 1] [--duration 30]
    deploy/load_test.py <host> --signup --login [--rate 2] [--duration 30]

Requests are sent on schedule whether or not earlier ones have returned, so an outage
shows up as failures rather than as a slower test. Exits non-zero if any request fails.
Uses only the standard library.

The default target is the public health check, which returns 200 only when the app is
up and can reach its database.

With --signup every request creates a new account (POST /sign-up/user, expecting 200),
named <prefix>-<n>. With --login every request logs in (POST /login, expecting 200 and a
token) as one account that the test creates first. With both, requests alternate between
the two endpoints. The prefix is printed at the end so the accounts can be counted and
deleted in the database afterwards.

Each line ends with the app slot (blue or green) that answered, as reported by the proxy.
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


def send(host, name, path, body, expect, timeout, results):
    started = time.monotonic()
    status, slot, error = None, "", ""
    try:
        conn = http.client.HTTPConnection(host, timeout=timeout)
        if body:
            conn.request("POST", path, json.dumps(body), {"Content-Type": "application/json"})
        else:
            conn.request("GET", path)
        response = conn.getresponse()
        answer = response.read()
        status = response.status
        slot = response.getheader("X-Slot", "")
        conn.close()
        if name == "login" and status == 200 and b'"token"' not in answer:
            status = "no token"
    except Exception as e:  # connection refused, reset, timeout, ...
        error = type(e).__name__
    ms = (time.monotonic() - started) * 1000
    ok = status == expect
    results.append((name, ok, ms))
    print(f"{datetime.now():%H:%M:%S.%f}"[:-3], "ok  " if ok else "FAIL",
          f"{name:8}" if name else "", status or error, f"{ms:.0f}ms", slot, flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("host", help="server address, optionally host:port")
    parser.add_argument("--rate", type=float, default=1, help="requests per second (default 1)")
    parser.add_argument("--duration", type=float, default=30, help="seconds to run (default 30)")
    parser.add_argument("--path", default="/actuator/health")
    parser.add_argument("--expect", type=int, default=200, help="status that counts as success")
    parser.add_argument("--signup", action="store_true", help="create a new account per request")
    parser.add_argument("--login", action="store_true", help="log in per request")
    parser.add_argument("--timeout", type=float, default=5, help="per-request timeout in seconds")
    args = parser.parse_args()

    prefix = f"loadtest-{secrets.token_hex(3)}"
    password = secrets.token_urlsafe(16)

    def signup(username):
        return ("sign-up", "/sign-up/user",
                {"username": username, "password": password, "email": username + "@example.com"}, 200)

    login = ("login", "/login", {"username": f"{prefix}-login", "password": password}, 200)

    results, threads = [], []
    if args.login:
        # The account that every login request uses.
        send(args.host, *signup(f"{prefix}-login"), args.timeout, results)
        if not results[0][1]:
            sys.exit("could not create the account to log in with")

    def request(n):
        if args.signup and args.login:
            return login if n % 2 else signup(f"{prefix}-{n}")
        if args.signup:
            return signup(f"{prefix}-{n}")
        return login if args.login else ("", args.path, None, args.expect)

    total = int(args.rate * args.duration)
    start = time.monotonic()
    try:
        for n in range(total):
            delay = start + n / args.rate - time.monotonic()
            if delay > 0:
                time.sleep(delay)
            thread = threading.Thread(target=send, args=(args.host, *request(n), args.timeout, results))
            thread.start()
            threads.append(thread)
    except KeyboardInterrupt:
        pass  # Ctrl+C: stop sending and print the summary
    for thread in threads:
        thread.join()

    print()
    for name in sorted({name for name, _, _ in results}):
        times = sorted(ms for n, _, ms in results if n == name)
        failed = sum(1 for n, ok, _ in results if n == name and not ok)
        print(f"{name or 'requests'}: sent {len(times)}, failed {failed}, "
              f"median {statistics.median(times):.0f}ms, slowest {times[-1]:.0f}ms")
    if args.signup or args.login:
        print(f"accounts created have the username prefix {prefix}-")
    sys.exit(1 if any(not ok for _, ok, _ in results) else 0)


if __name__ == "__main__":
    main()
