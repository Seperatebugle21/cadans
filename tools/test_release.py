#!/usr/bin/env python3
"""Tests of release.py, on an IPA of a few bytes. Usage: python3 tools/test_release.py"""
import datetime
import json
import plistlib
import re
import struct
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest import mock

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import release  # noqa: E402

VERSION = re.search(r"^CADANS_VERSION=(.+)$", (release.ROOT / "gradle.properties").read_text(), re.M).group(1)


def program(rights):
    """The smallest program that has a signature with a list of rights."""
    text = plistlib.dumps(rights)
    blob = struct.pack(">II", 0xFADE7171, len(text) + 8) + text
    signature = struct.pack(">IIIII", 0xFADE0CC0, 20 + len(blob), 1, 5, 20) + blob
    header = struct.pack("<IiiIIIII", 0xFEEDFACF, 0, 0, 2, 2, 40, 0, 0)
    commands = struct.pack("<IIQQ", 0x32, 24, 0, 0) + struct.pack("<IIII", 0x1D, 16, len(header) + 40, len(signature))
    return header + commands + signature


def ipa(folder):
    path = Path(folder) / "cadans.ipa"
    app = {"CFBundleIdentifier": "app.cadans.ios", "CFBundleShortVersionString": VERSION, "CFBundleVersion": "7", "MinimumOSVersion": "17.0", "CFBundleExecutable": "Cadans", "NSCameraUsageDescription": "Barcodes"}
    widget = {"CFBundleExecutable": "Widgets", "CFBundleIdentifier": "app.cadans.ios.widgets"}
    with zipfile.ZipFile(path, "w") as file:
        file.writestr("Payload/Cadans.app/PlugIns/W.appex/Info.plist", plistlib.dumps(widget))
        file.writestr("Payload/Cadans.app/PlugIns/W.appex/Widgets", program({"com.apple.security.application-groups": ["group.app.cadans"]}))
        file.writestr("Payload/Cadans.app/Info.plist", plistlib.dumps(app, fmt=plistlib.FMT_BINARY))
        file.writestr("Payload/Cadans.app/Cadans", program({"com.apple.developer.healthkit": True, "application-identifier": "TEAM.app.cadans.ios"}))
        file.writestr("Payload/Cadans.app/Some.bundle/Info.plist", plistlib.dumps({"CFBundleIdentifier": "other"}))
    return path


class ReleaseTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)
        self.ipa = ipa(folder.name)

    def make(self, version=VERSION, build=7):
        with mock.patch.object(release, "read_apk", return_value={"bundle": "app.cadans", "version": version, "build": build, "size": 5}):
            release.make(self.ipa, "cadans.apk", self.folder / "out", "https://example.com/")
        return {name: json.loads((self.folder / "out" / name).read_text("utf-8")) for name in ("cadans.json", "source.json", "scarlet.json")}

    def test_the_source_says_exactly_what_the_app_asks(self):
        app = self.make()["source.json"]["apps"][0]
        self.assertEqual(app["appPermissions"], {
            "entitlements": ["com.apple.developer.healthkit", "com.apple.security.application-groups"],
            "privacy": {"NSCameraUsageDescription": "Barcodes"},
        })

    def test_every_app_that_signs_finds_the_version_where_it_looks(self):
        """AltStore and SideStore stop at the first thing that is missing, so these are all that their code asks for."""
        whole = self.make()["source.json"]
        for key in ("name", "identifier", "sourceURL", "apps"):
            self.assertTrue(whole[key], key)
        app = whole["apps"][0]
        for key in ("name", "bundleIdentifier", "developerName", "localizedDescription", "iconURL", "versions"):
            self.assertTrue(app[key], key)
        newest = app["versions"][0]
        self.assertEqual((newest["version"], newest["buildVersion"], newest["minOSVersion"]), (VERSION, "7", "17.0"))
        # The older way to write it, for ESign and others.
        for old, new in {"version": "version", "versionDate": "date", "downloadURL": "downloadURL", "size": "size", "versionDescription": "localizedDescription"}.items():
            self.assertEqual(app[old], newest[new], old)
        self.assertEqual(app["size"], self.ipa.stat().st_size)
        datetime.date.fromisoformat(newest["date"])
        self.assertNotIn("marketplaceID", app)
        self.assertTrue(newest["downloadURL"].endswith(f"/v{VERSION}/cadans.ipa"))

    def test_scarlet_has_its_own_format(self):
        whole = self.make()["scarlet.json"]
        self.assertEqual(set(whole["META"]), {"repoName", "repoIcon"})
        app = whole["Health"][0]
        self.assertEqual((app["version"], app["bundleID"]), (VERSION, "app.cadans.ios"))
        self.assertTrue(app["down"].endswith("/cadans.ipa"))

    def test_the_app_reads_the_same_news_in_every_language(self):
        made = self.make()["cadans.json"]
        self.assertEqual((made["version"], made["build"], made["page"]), (VERSION, 7, "https://example.com/"))
        self.assertEqual(set(made["news"]), {"en", "nl", "fr", "de"})
        self.assertEqual(len({len(lines) for lines in made["news"].values()}), 1)
        text = (self.folder / "out/notes.md").read_text("utf-8")
        for language, name in release.LANGUAGES.items():
            self.assertIn(f"### {name}\n\n- {made['news'][language][0]}\n", text)
            for own in made["own"].values():
                self.assertFalse(set(own[language]) & set(made["news"][language]))
                self.assertTrue(all(f"\n- {line}\n" in text for line in own[language]))
        self.assertIn("build 7.", text)

    def test_two_different_versions_do_not_go_out_together(self):
        with self.assertRaises(SystemExit):
            self.make(build=8)
        with self.assertRaises(SystemExit):
            self.make(version="0.0.1")

    def test_never_gives_out_what_did_not_pass_or_is_not_ours(self):
        run = {"id": 1, "head_repository": {"full_name": release.REPO}, "event": "push", "path": ".github/workflows/ci.yml", "status": "completed", "head_sha": "a"}
        for wrong, jobs in (
            ({"head_repository": {"full_name": "somebody/cadans"}}, ["success"]),
            ({"event": "pull_request"}, ["success"]),
            ({"path": ".github/workflows/other.yml"}, ["success"]),
            ({"status": "in_progress"}, ["success"]),
            ({}, ["success", "failure"]),
        ):
            answers = [json.dumps(run | wrong), json.dumps({"jobs": [{"name": "x", "conclusion": c} for c in jobs]})]
            with mock.patch.object(release, "gh", side_effect=answers) as gh, self.assertRaises(SystemExit):
                release.publish("1")
            self.assertLessEqual(gh.call_count, 2)


if __name__ == "__main__":
    unittest.main()
