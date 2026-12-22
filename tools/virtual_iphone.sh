#!/bin/bash
# Finds a virtual iPhone, or makes one, starts it and gives its number to the next steps of the build.
# On a fresh Mac the list of devices can be empty for a while, above all when Xcode is not the standard one.
set -uo pipefail
want="${1:-iPhone 17 Pro}"
find_phone() { xcrun simctl list devices available | grep -E "^ +$want \(" | tail -1 | grep -oE "[0-9A-F]{8}(-[0-9A-F]{4}){3}-[0-9A-F]{12}"; }
id=""
for try in 1 2 3 4 5 6 7 8 9 10 11 12; do
  id=$(find_phone) && break
  runtime=$(xcrun simctl list runtimes available | grep -E "^iOS 2" | tail -1 | grep -oE "com\.apple\.CoreSimulator\.SimRuntime\.[A-Za-z0-9-]+")
  if [ -n "$runtime" ]; then id=$(xcrun simctl create "$want" "$want" "$runtime") && break; fi
  echo "No virtual iPhone yet ($try)"
  sleep 10
done
if [ -z "$id" ]; then
  xcrun simctl list runtimes
  xcrun simctl list devices
  xcrun simctl runtime list
  exit 1
fi
xcrun simctl bootstatus "$id" -b | tail -1
xcrun simctl list devices | grep -B30 "$id" | grep -E "^--|$id" | tail -2
[ -z "${GITHUB_ENV:-}" ] || echo "PHONE=platform=iOS Simulator,id=$id" >> "$GITHUB_ENV"
