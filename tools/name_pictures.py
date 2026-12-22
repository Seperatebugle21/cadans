"""Gives the pictures of a UI test their own names, instead of the ids Xcode uses."""

import json
import sys
from pathlib import Path

folder = Path(sys.argv[1])
manifest = json.loads((folder / "manifest.json").read_text())
seen: dict[str, int] = {}
for test in manifest:
    for item in test["attachments"]:
        source = folder / item["exportedFileName"]
        if source.suffix != ".png" or not source.exists():
            continue
        name = item["suggestedHumanReadableName"].split("_")[0]
        seen[name] = seen.get(name, 0) + 1
        source.rename(folder / f"{name}{'' if seen[name] == 1 else f'-{seen[name]}'}.png")
print(f"{sum(seen.values())} pictures")
