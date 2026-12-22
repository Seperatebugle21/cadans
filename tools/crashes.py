#!/usr/bin/env python3
"""Prints why the app stopped, from the reports that macOS keeps of programs that crashed on a virtual iPhone.

    python3 tools/crashes.py ~/Library/Logs/DiagnosticReports
"""
import json
import sys
from pathlib import Path


def frames(thread, images):
    for frame in thread.get("frames", [])[:40]:
        image = images[frame["imageIndex"]].get("name", "?") if frame.get("imageIndex", -1) < len(images) else "?"
        place = f" ({frame['sourceFile']}:{frame.get('sourceLine', 0)})" if "sourceFile" in frame else ""
        yield f"    {image}  {frame.get('symbol', hex(frame.get('imageOffset', 0)))}{place}"


def show(path):
    # The first line describes the report, the rest is the report.
    head, _, body = path.read_text(errors="replace").partition("\n")
    print(f"\n{path.name}: {head[:200]}")
    try:
        report = json.loads(body)
    except ValueError:
        print(body[:6000])
        return
    for key in ("captureTime", "exception", "termination", "asi", "ktriageinfo"):
        if key in report:
            print(f"  {key}: {json.dumps(report[key])[:1500]}")
    for thread in report.get("lastExceptionBacktrace") and [{"frames": report["lastExceptionBacktrace"]}] or []:
        print("  exception thrown at", *frames(thread, report["usedImages"]), sep="\n")
    for index, thread in enumerate(report.get("threads", [])):
        if thread.get("triggered") or index == report.get("faultingThread"):
            print(f"  thread {index} {thread.get('name') or thread.get('queue') or ''}", *frames(thread, report["usedImages"]), sep="\n")


if __name__ == "__main__":
    reports = sorted(p for p in Path(sys.argv[1]).expanduser().rglob("*.ips"))
    print(f"{len(reports)} reports")
    for report in [p for p in reports if "adans" in p.name][-5:]:
        show(report)
