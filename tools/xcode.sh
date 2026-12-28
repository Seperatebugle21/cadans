#!/bin/bash
# Runs xcodebuild on the iOS project and shows only what matters. The whole log is kept in out/.
# Every line comes at once, so that a run that is stopped still tells how far it came.
# Usage: tools/xcode.sh <action> [more xcodebuild arguments]
set -o pipefail
cd "$(dirname "$0")/.." || exit 1
mkdir -p out
log="out/xcodebuild-$(date +%s).log"
xcodebuild -project iosApp/Cadans.xcodeproj -scheme Cadans -derivedDataPath iosApp/build -skipPackagePluginValidation -IDEBuildingContinueBuildingAfterErrors=YES "$@" 2>&1 | tee "$log" |
  grep --line-buffered -E "error:|Kotlin exception|Fatal error|warning: .*(iosApp|Cadans)|^\*\* |Test (Case|Suite).*(passed|failed)|XCTAssert|^TREE |^##\[|ACCESSIBILITY|Executed [0-9]+ test|e: |FAILURE|What went wrong"
status=${PIPESTATUS[0]}
[ "$status" -eq 0 ] || {
  # What a test through the screen did just before it failed, with the place of each tap.
  awk '/^Test Case .* started/ { n = 0 }
    /^ +t = / { if (!broken) step[n++] = $0 }
    /: error: / { broken = 1 }
    /^Test Case .* failed/ { print "STEPS before " $0; for (i = (n > 70 ? n - 70 : 0); i < n; i++) print "STEP " substr(step[i], 1, 220) }
    /^Test Case .*(passed|failed|started)/ { broken = 0 }' "$log"
  echo "--- last lines of $log"
  tail -60 "$log"
}
exit "$status"
