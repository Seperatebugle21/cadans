#!/usr/bin/env python3
"""Ask osv.dev about known vulnerabilities in the libraries that ship in the apps.

Only names and versions of public libraries are sent. Ends with an error when something is found.
Usage: python3 tools/check_dependencies.py [--list]
"""
import json
import re
import subprocess
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SHIPPED = [(":androidApp", "releaseRuntimeClasspath"), (":shared", "iosArm64CompileKlibraries")]
LINE = re.compile(r"--- ([\w.\-]+):([\w.\-]+)(?::([\w.\-+]+))?(?: -> (?:([\w.\-]+):([\w.\-]+):)?([\w.\-+]+))?")


def parse(report):
    """Reads the tree that `gradle dependencies` prints. After an arrow stands the version that was chosen."""
    found = set()
    for line in report.splitlines():
        match = LINE.search(line)
        if not match or line.rstrip().endswith("FAILED"):
            continue
        group, name, asked, new_group, new_name, chosen = match.groups()
        version = chosen or asked
        if version:
            found.add((f"{new_group or group}:{new_name or name}", version))
    return found


def shipped():
    found = set()
    for project, configuration in SHIPPED:
        command = ["./gradlew", "-q", "--console=plain", f"{project}:dependencies", "--configuration", configuration]
        result = subprocess.run(command, cwd=ROOT, capture_output=True, text=True)
        if result.returncode != 0:
            sys.exit(f"Gradle could not list {project} {configuration}:\n{result.stdout[-2000:]}\n{result.stderr[-4000:]}")
        part = parse(result.stdout)
        if not part:
            sys.exit(f"No libraries found in {project} {configuration}, so nothing was checked")
        print(f"{project} {configuration}: {len(part)} libraries")
        found |= part
    return sorted(found)


def vulnerable(libraries):
    body = {"queries": [{"package": {"name": name, "ecosystem": "Maven"}, "version": version} for name, version in libraries]}
    request = urllib.request.Request("https://api.osv.dev/v1/querybatch", json.dumps(body).encode(), {"Content-Type": "application/json"})
    with urllib.request.urlopen(request, timeout=60) as answer:
        results = json.load(answer)["results"]
    if len(results) != len(libraries):
        sys.exit("The answer does not cover every library")
    return [(name, version, [v["id"] for v in result["vulns"]]) for (name, version), result in zip(libraries, results) if result.get("vulns")]


def main():
    libraries = shipped()
    if "--list" in sys.argv:
        return print("\n".join(f"{name} {version}" for name, version in libraries))
    bad = vulnerable(libraries)
    for name, version, ids in bad:
        print(f"{name} {version}: " + ", ".join(f"https://osv.dev/vulnerability/{i}" for i in ids))
    print(f"{len(libraries)} libraries checked, {len(bad)} with known vulnerabilities")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
