#!/usr/bin/env python3
"""Run the isolated Fabric client fixture before Minecraft opens a window."""
import argparse
import os
from pathlib import Path
import subprocess

root = Path(__file__).resolve().parents[1]
wrapper = "gradlew.bat" if os.name == "nt" else "gradlew"
gradle = next(path / wrapper for path in (root, root.parent) if (path / wrapper).exists())
parser = argparse.ArgumentParser()
parser.add_argument("--mc", default="26.4.1", choices=["26.1.2", "26.2", "26.3", "26.4", "26.4.1"])
parser.add_argument("--offline", action="store_true")
args = parser.parse_args()
log = root / f"build/probe/client-{args.mc}.log"
log.parent.mkdir(parents=True, exist_ok=True)
command = [str(gradle), "-PspectatorProbe", f"-Pminecraft_version={args.mc}", "runClient", "-x", "downloadAssets"]
if args.offline:
    command.append("--offline")
with log.open("wb") as output:
    result = subprocess.run(command, cwd=root, stdout=output, stderr=subprocess.STDOUT)
if result.returncode or "SPECTATOR_PROBE_OK" not in log.read_text(encoding="utf-8", errors="replace"):
    raise SystemExit(f"Spectator probe failed. See {log}")
print(f"Spectator Fabric client probe passed on {args.mc}. See {log}")
