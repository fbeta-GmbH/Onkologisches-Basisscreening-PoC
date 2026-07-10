#!/usr/bin/env python3
import os
import socket
import sys
import time
from pathlib import Path

host = os.getenv("MLLP_HOST", "mirth-connect")
port = int(os.getenv("MLLP_PORT", "2575"))
samples_dir = Path(os.getenv("HL7_SAMPLE_DIR", "/samples"))
retry_seconds = int(os.getenv("HL7_SENDER_RETRY_SECONDS", "60"))

def to_mllp_payload(raw: str) -> bytes:
    normalized = raw.replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\r")
    return b"\x0b" + normalized.encode("utf-8") + b"\x1c\x0d"

def send(path: Path) -> None:
    payload = to_mllp_payload(path.read_text(encoding="utf-8"))
    with socket.create_connection((host, port), timeout=10) as sock:
        sock.sendall(payload)
        sock.settimeout(10)
        response = sock.recv(8192)
    print(f"{path.name}: ACK/response: {response.decode('utf-8', errors='replace')}", flush=True)


def main() -> int:
    files = sorted(samples_dir.glob("*.hl7"))
    if not files:
        print(f"No .hl7 sample files found in {samples_dir}", file=sys.stderr)
        return 2

    for path in files:
        deadline = time.time() + retry_seconds
        while True:
            try:
                send(path)
                break
            except Exception as exc:
                if time.time() >= deadline:
                    print(f"{path.name}: MLLP target not reachable after {retry_seconds}s: {exc}", file=sys.stderr)
                    return 1
                print(f"{path.name}: waiting for MLLP target {host}:{port}: {exc}", flush=True)
                time.sleep(2)
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
