#!/usr/bin/env python3
"""Gives out a version: puts the IPA and the APK of a finished run on GitHub, where everybody can download them.

Usage: release.py publish <run id>              in CI, through "only: release" in ci.yml
       release.py files <ipa> <apk> <folder>    only makes the files, to look at them

A download of a run needs an account on GitHub and disappears after a while. A release does not. Next to the two apps it
gets these files:

  cadans.json    what the app reads to know that there is a newer version (UpdateBook.kt)
  source.json    a source for AltStore, SideStore, Flare Store, ESign, Feather and others that read the format of AltStore
  scarlet.json   the same for Scarlet, which has a format of its own

AltStore refuses an app that asks for more than its source says, so this reads that from the IPA itself.
"""
import datetime
import json
import os
import plistlib
import re
import struct
import subprocess
import sys
import tempfile
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REPO = "Seperatebugle21/cadans"
SITE = f"https://github.com/{REPO}"
PAGE = "https://seperatebugle21.github.io/cadans/"
LANGUAGES = {"en": "English", "nl": "Nederlands", "fr": "Français", "de": "Deutsch"}
SUBTITLE = "Training, food and sleep in one free app"
ABOUT = (
    "Cadans puts your training, your food and your sleep in one app. Plans and a coach, 2,500 exercises with a drawing, "
    "a barcode scanner, challenges with friends. It is free, without ads, and works without an account and without internet."
)
# Not what the app asks for, but who signed it. The signing app fills these in itself, and AltStore leaves them out too.
OF_THE_SIGNER = {"application-identifier", "com.apple.developer.team-identifier"}


def entitlements(program):
    """What an app may do, from the signature at the end of its program."""
    if struct.unpack_from("<I", program)[0] != 0xFEEDFACF:
        raise SystemExit("This is not a program for an iPhone")
    count, at = struct.unpack_from("<I", program, 16)[0], 32
    for _ in range(count):
        command, size = struct.unpack_from("<II", program, at)
        if command == 0x1D:  # LC_CODE_SIGNATURE
            start = struct.unpack_from("<I", program, at + 8)[0]
            for part in range(struct.unpack_from(">I", program, start + 8)[0]):
                blob = start + struct.unpack_from(">I", program, start + 16 + part * 8)[0]
                magic, length = struct.unpack_from(">II", program, blob)
                if magic == 0xFADE7171:
                    return plistlib.loads(program[blob + 8:blob + length])
        at += size
    return {}


def read_ipa(path):
    with zipfile.ZipFile(path) as ipa:
        infos = [n for n in ipa.namelist() if re.fullmatch(r"Payload/[^/]+\.app/(PlugIns/[^/]+\.appex/)?Info\.plist", n)]
        app = plistlib.loads(ipa.read(min(infos, key=len)))
        asks, why = set(), {}
        for name in infos:
            info = plistlib.loads(ipa.read(name))
            asks |= entitlements(ipa.read(name.replace("Info.plist", info["CFBundleExecutable"]))).keys() - OF_THE_SIGNER
            why |= {key: text for key, text in info.items() if key.endswith("UsageDescription")}
    return {
        "bundle": app["CFBundleIdentifier"],
        "version": app["CFBundleShortVersionString"],
        "build": int(app["CFBundleVersion"]),
        "oldest": app["MinimumOSVersion"],
        "size": Path(path).stat().st_size,
        "entitlements": sorted(asks),
        "privacy": dict(sorted(why.items())),
    }


def read_apk(path):
    tool = sorted(Path(os.environ["ANDROID_HOME"]).glob("build-tools/*/aapt2"))[-1]
    said = subprocess.run([tool, "dump", "badging", path], check=True, capture_output=True, text=True).stdout
    name, build, version = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", said).groups()
    return {"bundle": name, "version": version, "build": int(build), "size": Path(path).stat().st_size}


def news(version, *phones):
    """What is new in a version, in every language, from the same file as the app. Of what is only new on "ios" or "android" just that of the named phones."""
    lines = [[part.strip() for part in line.split(" | ")] for line in (ROOT / "i18n/news.psv").read_text("utf-8").splitlines() if line and line[0] != "#"]
    return {language: [line[1 + n] for line in lines if line[0] in (version, *(f"{version} {phone}" for phone in phones))] for n, language in enumerate(LANGUAGES)}


def source(app, new, date):
    """The newest way to write a version is in "versions". ESign and older apps read the lines below it."""
    tag = f"v{app['version']}"
    raw = f"https://raw.githubusercontent.com/{REPO}/{tag}"
    icon = f"{raw}/iosApp/App/Resources/Assets.xcassets/AppIcon.appiconset/icon.png"
    link = f"{SITE}/releases/download/{tag}/cadans.ipa"
    changes = "\n".join(f"• {line}" for line in new["en"])
    pictures = [f"{raw}/docs/site/{picture.name}" for picture in sorted((ROOT / "docs/site").glob("phone-*.jpg"))]
    return {
        "name": "Cadans",
        "identifier": "app.cadans.source",
        "sourceURL": f"{SITE}/releases/latest/download/source.json",
        "subtitle": SUBTITLE,
        "description": ABOUT,
        "website": SITE,
        "iconURL": icon,
        "tintColor": "#FF6540",
        "featuredApps": [app["bundle"]],
        "apps": [{
            "name": "Cadans",
            "bundleIdentifier": app["bundle"],
            "developerName": "Cadans",
            "subtitle": SUBTITLE,
            "localizedDescription": ABOUT,
            "iconURL": icon,
            "tintColor": "#FF6540",
            "category": "lifestyle",
            "screenshotURLs": pictures,
            "versions": [{
                "version": app["version"],
                "buildVersion": str(app["build"]),
                "date": date,
                "localizedDescription": changes,
                "downloadURL": link,
                "size": app["size"],
                "minOSVersion": app["oldest"],
            }],
            "appPermissions": {"entitlements": app["entitlements"], "privacy": app["privacy"]},
            "version": app["version"],
            "versionDate": date,
            "versionDescription": changes,
            "downloadURL": link,
            "size": app["size"],
        }],
        "news": [],
    }


def scarlet(app, new):
    of = source(app, new, "")["apps"][0]
    return {
        "META": {"repoName": "Cadans", "repoIcon": of["iconURL"]},
        "Health": [{
            "name": "Cadans",
            "version": app["version"],
            "down": of["downloadURL"],
            "category": "Health",
            "description": ABOUT,
            "changelog": of["versionDescription"],
            "bundleID": app["bundle"],
            "icon": of["iconURL"],
            "dev": "Cadans",
            "screenshots": of["screenshotURLs"],
        }],
    }


def notes(app, new):
    """The text on GitHub. The page for friends finds its own language in it by the headings."""
    parts = [f"### {name}\n\n" + "\n".join(f"- {line}" for line in new[language]) for language, name in LANGUAGES.items()]
    return "\n\n".join(parts) + f"""

---

**Android:** open `cadans.apk` on your phone. **iPhone:** `cadans.ipa` has no signature, so an app such as AltStore, SideStore, Flare Store, Feather or ESign has to sign it. Add this source there, and it also tells you about new versions:

```
{SITE}/releases/latest/download/source.json
```

Install it over the version that you have, then everything stays. Made by build {app['build']}."""


def make(ipa, apk, folder, page):
    app, android = read_ipa(ipa), read_apk(apk)
    if (app["version"], app["build"]) != (android["version"], android["build"]):
        raise SystemExit(f"The two apps are not the same version: {app['version']} ({app['build']}) and {android['version']} ({android['build']})")
    new = news(app["version"])
    if not new["en"]:
        raise SystemExit(f"i18n/news.psv says nothing about {app['version']}")
    today = datetime.datetime.now(datetime.timezone.utc).date().isoformat()
    folder.mkdir(parents=True, exist_ok=True)
    own = {phone: {language: [line for line in lines if line not in new[language]] for language, lines in news(app["version"], phone).items()} for phone in ("ios", "android")}
    release = {"version": app["version"], "build": app["build"], "page": page, "ipa": app["size"], "apk": android["size"], "news": new, "own": own}
    iphone = news(app["version"], "ios")
    for name, content in {"cadans.json": release, "source.json": source(app, iphone, today), "scarlet.json": scarlet(app, iphone)}.items():
        (folder / name).write_text(json.dumps(content, ensure_ascii=False, indent=2) + "\n", "utf-8")
    (folder / "notes.md").write_text(notes(app, news(app["version"], "ios", "android")) + "\n", "utf-8")
    return app


def gh(*command):
    done = subprocess.run(["gh", *command], capture_output=True, text=True)
    if done.returncode:
        raise SystemExit(f"gh {command[0]} {command[1]} did not work: {done.stderr.strip()}")
    return done.stdout


def answers(address):
    """Whether a page is there. The owner has to turn it on once."""
    try:
        with urllib.request.urlopen(address, timeout=20) as page:
            return page.status == 200
    except OSError:
        return False


def place(built):
    """The commit that the version points to. GitHub refuses a run to point to a commit with other workflows than the branch
    has now. Then it becomes the commit of this run, but only when the app is the same in both."""
    now = os.environ.get("GITHUB_SHA", built)
    if now == built:
        return built
    changed = [file["filename"] for file in json.loads(gh("api", f"repos/{REPO}/compare/{built}...{now}"))["files"]]
    if not any(name.startswith(".github/workflows/") for name in changed):
        return built
    other = [name for name in changed if not name.startswith((".github/", "docs/", "tools/")) and not name.endswith(".md")]
    if other or len(changed) >= 300:
        raise SystemExit(f"The app changed after this run, so it needs a new one: {other[:5]}")
    print(f"Points to {now[:7]}, which has the same app as {built[:7]}")
    return now


def publish(number):
    run = json.loads(gh("api", f"repos/{REPO}/actions/runs/{int(number)}"))
    # Anybody can start a run with a pull request from a copy of this repository. Such an app is never given out.
    if run["head_repository"]["full_name"] != REPO or run["event"] not in ("push", "workflow_dispatch") or run["path"] != ".github/workflows/ci.yml":
        raise SystemExit("This run is not one of ours")
    jobs = json.loads(gh("api", f"repos/{REPO}/actions/runs/{run['id']}/jobs?per_page=100"))["jobs"]
    if run["status"] != "completed" or any(job["conclusion"] == "failure" for job in jobs):
        raise SystemExit("Not every test of this run passed")
    for job in jobs:
        print(f"{job['conclusion']:>10}  {job['name']}")

    folder = Path(tempfile.mkdtemp())
    for artifact in ("cadans-ios-unsigned-ipa", "cadans-android-apk"):
        gh("run", "download", str(run["id"]), "--repo", REPO, "--name", artifact, "--dir", str(folder))
    ipa, apk = (folder / "cadans-ios-unsigned.ipa").rename(folder / "cadans.ipa"), (folder / "cadans-android.apk").rename(folder / "cadans.apk")
    signer = subprocess.run([ROOT / "tools/android_key.sh", "whose", apk], check=True, capture_output=True, text=True).stdout
    if "CN=Cadans" not in signer:
        raise SystemExit("The APK is not signed with the key of Cadans, so it would not install over the version before it")

    app = make(ipa, apk, folder, PAGE if answers(PAGE) else f"{SITE}/releases/latest")
    tag, small = f"v{app['version']}", [str(folder / name) for name in ("cadans.json", "source.json", "scarlet.json")]
    there = [release for release in json.loads(gh("api", f"repos/{REPO}/releases?per_page=100")) if release["tag_name"] == tag]
    if there:
        # Once somebody has a version, its name never means something else: SideStore only compares that name.
        if f"build {app['build']}." not in there[0]["body"]:
            raise SystemExit(f"{tag} is given out already. Raise CADANS_VERSION in gradle.properties and iosApp/project.yml.")
        gh("release", "upload", tag, *small, "--repo", REPO, "--clobber")
        print(f"{tag} was there already, and got its small files again")
        return
    gh("release", "create", tag, str(ipa), str(apk), *small, "--repo", REPO, "--target", place(run["head_sha"]), "--title", f"Cadans {app['version']}", "--notes-file", str(folder / "notes.md"), "--latest")
    print(f"{SITE}/releases/tag/{tag}")


if __name__ == "__main__":
    if sys.argv[1:2] == ["publish"] and len(sys.argv) == 3:
        publish(sys.argv[2])
    elif sys.argv[1:2] == ["files"] and len(sys.argv) == 5:
        print(json.dumps(make(sys.argv[2], sys.argv[3], Path(sys.argv[4]), PAGE), indent=2))
    else:
        raise SystemExit(__doc__)
