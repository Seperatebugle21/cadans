#!/usr/bin/env python3
"""Watches the app on a virtual iPhone while the tests run, and writes down what it does when it no longer answers.

    python3 tools/hangs.py out/hangs &

Once in a while it looks at what the main thread does. When that thread did not come back to wait for the next touch
three times in a row, the app hangs, and the last look is kept.
"""
import re
import subprocess
import sys
import time
from pathlib import Path

WAITING = "__CFRunLoopServiceMachPort"


def look(pid, file):
    subprocess.run(["sudo", "-n", "sample", pid, "1", "-mayDie", "-file", str(file)], capture_output=True, timeout=60, check=False)
    text = file.read_text(errors="replace") if file.exists() else ""
    graph = text.partition("Call graph:")[2].partition("Total number in stack")[0]
    # The first thread is the one that draws.
    return re.split(r"\n    \d+ Thread_", graph)[:2]


def main(folder):
    folder.mkdir(parents=True, exist_ok=True)
    busy, kept, before = 0, 0, None
    while kept < 5:
        time.sleep(8)
        pid = subprocess.run(["pgrep", "-n", "-x", "Cadans"], capture_output=True, text=True, check=False).stdout.strip()
        if not pid:
            continue
        try:
            thread = "\n".join(look(pid, folder / "look.txt"))
        except subprocess.TimeoutExpired:
            continue
        busy = busy + 1 if thread.strip() and WAITING not in thread and pid == before else 0
        before = pid
        if busy == 3:
            kept += 1
            (folder / f"hang-{kept}.txt").write_text(thread)


def show(folder):
    found = sorted(folder.glob("hang-*.txt"))
    print(f"{len(found)} times the app no longer answered")
    for file in found[:2]:
        print(f"\n{file.name}")
        # Without the drawings of the tree in front, the names fit.
        for line in file.read_text().splitlines()[:260]:
            print(re.sub(r"^[\s+!:|]*", lambda m: " " * (len(m.group()) // 2), line)[:230])


if __name__ == "__main__":
    place = Path(sys.argv[-1])
    show(place) if "--show" in sys.argv else main(place)
