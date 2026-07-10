#!/usr/bin/env python3
import os
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

backend_url = os.getenv("HL7_BACKEND_URL", "http://backend:8080/api/integration/hl7v2/adt")
secret = os.getenv("MIRTH_INTEGRATION_SHARED_SECRET", "dev-mirth-secret")
samples_dir = Path(os.getenv("HL7_SAMPLE_DIR", "/samples"))
retry_seconds = int(os.getenv("HL7_SENDER_RETRY_SECONDS", "60"))

def post_message(path: Path) -> None:
    data = path.read_bytes()
    req = urllib.request.Request(
        backend_url,
        data=data,
        method="POST",
        headers={
            "Content-Type": "text/plain; charset=utf-8",
            "X-Mirth-Secret": secret,
        },
    )
    with urllib.request.urlopen(req, timeout=10) as resp:
        body = resp.read().decode("utf-8", errors="replace")
        print(f"{path.name}: HTTP {resp.status} {body}", flush=True)


def main() -> int:
    files = sorted(samples_dir.glob("*.hl7"))
    if not files:
        print(f"No .hl7 sample files found in {samples_dir}", file=sys.stderr)
        return 2

    for path in files:
        deadline = time.time() + retry_seconds
        while True:
            try:
                post_message(path)
                break
            except urllib.error.HTTPError as exc:
                body = exc.read().decode("utf-8", errors="replace")
                print(f"{path.name}: HTTP {exc.code} {body}", file=sys.stderr, flush=True)
                return 1
            except Exception as exc:
                if time.time() >= deadline:
                    print(f"{path.name}: backend not reachable after {retry_seconds}s: {exc}", file=sys.stderr)
                    return 1
                print(f"{path.name}: waiting for backend: {exc}", flush=True)
                time.sleep(2)
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
