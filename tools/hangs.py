#!/usr/bin/env python3
"""Watches the app on a virtual iPhone while the tests run, and writes down what it does when it no longer answers.

    python3 tools/hangs.py out/hangs &

Once in a while it looks at what the main thread does. When that thread did not come back to wait for the next touch
three times in a row, for twenty seconds, the app hangs, and that look is kept.

Of the first minutes after each start it also keeps one line per look: how busy the Mac was, and what the app was doing.
That tells an app that is stuck from a virtual iPhone that gets no time.
"""
import re
import subprocess
import sys
import time
from pathlib import Path

WAITING = "__CFRunLoopServiceMachPort"
OPENING = 100


def words(*command):
    try:
        return subprocess.run(command, capture_output=True, text=True, check=False, timeout=30).stdout
    except subprocess.TimeoutExpired:
        return ""


def deepest(thread):
    """The names at the end of the path that the thread was on most of the time."""
    path, depth = [], -1
    for line in thread.splitlines()[1:]:
        found = re.match(r"^([\s+!:|]*)\d+\s+(.*)", line)
        if not found or len(found[1]) <= depth:
            break
        depth = len(found[1])
        path.append(re.sub(r"\s+\(in .*", "", found[2])[:90])
    return " < ".join(reversed(path[-9:]))


def around(age, thread):
    """How busy the Mac is, and with what."""
    load = re.search(r"load averages?: ([\d.]+)", words("uptime"))
    first = [line.split(None, 1) for line in words("ps", "-Aro", "pcpu,comm").splitlines()[1:6]]
    others = ", ".join(f"{name.rsplit('/', 1)[-1]} {share}%" for share, name in first)
    doing = "waits for a touch" if WAITING in thread else deepest(thread) or "nothing to see"
    return f"{age:4.0f} s  load {load[1] if load else '?'}  [{others}]  {doing}"


def look(pid, file):
    subprocess.run(["sudo", "-n", "sample", pid, "1", "-mayDie", "-file", str(file)], capture_output=True, timeout=60, check=False)
    text = file.read_text(errors="replace") if file.exists() else ""
    graph = text.partition("Call graph:")[2].partition("Total number in stack")[0]
    # The first thread is the one that draws.
    return re.split(r"\n    \d+ Thread_", graph)[:2]


def main(folder):
    folder.mkdir(parents=True, exist_ok=True)
    busy, kept, before, since, told = [], 0, None, 0.0, False
    while kept < 5:
        young = before is not None and time.time() - since < OPENING
        time.sleep(4 if young else 8)
        pid = subprocess.run(["pgrep", "-n", "-x", "Cadans"], capture_output=True, text=True, check=False).stdout.strip()
        if not pid:
            continue
        if pid != before:
            since = time.time()
        try:
            thread = "\n".join(look(pid, folder / "look.txt"))
        except subprocess.TimeoutExpired:
            continue
        if not thread.strip() or WAITING in thread or pid != before:
            busy, told = [], False
        else:
            busy.append(time.time())
        before = pid
        if time.time() - since < OPENING:
            with (folder / "starts.txt").open("a") as notes:
                notes.write(f"{time.strftime('%H:%M:%S')} {pid} {around(time.time() - since, thread)}\n")
        if not told and len(busy) >= 3 and busy[-1] - busy[0] >= 20:
            kept, told = kept + 1, True
            (folder / f"hang-{kept}.txt").write_text(thread)


def show(folder):
    found = sorted(folder.glob("hang-*.txt"))
    print(f"{len(found)} times the app no longer answered")
    starts = folder / "starts.txt"
    if starts.exists():
        print("The first minutes after each start:", starts.read_text()[:60_000], sep="\n")
    for file in found[:2]:
        print(f"\n{file.name}")
        # Without the drawings of the tree in front, the names fit.
        for line in file.read_text().splitlines()[:260]:
            print(re.sub(r"^[\s+!:|]*", lambda m: " " * (len(m.group()) // 2), line)[:230])


if __name__ == "__main__":
    place = Path(sys.argv[-1])
    show(place) if "--show" in sys.argv else main(place)
