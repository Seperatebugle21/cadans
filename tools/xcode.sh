#!/bin/bash
# Runs xcodebuild on the iOS project and shows only what matters. The whole log is kept in out/.
# Usage: tools/xcode.sh <action> [more xcodebuild arguments]
set -o pipefail
cd "$(dirname "$0")/.." || exit 1
mkdir -p out
log="out/xcodebuild-$(date +%s).log"
xcodebuild -project iosApp/Cadans.xcodeproj -scheme Cadans -derivedDataPath iosApp/build -skipPackagePluginValidation -IDEBuildingContinueBuildingAfterErrors=YES "$@" 2>&1 | tee "$log" |
  grep -E "error:|Kotlin exception|Fatal error|warning: .*(iosApp|Cadans)|^\*\* |Test (Case|Suite).*(passed|failed)|XCTAssert|^TREE |ACCESSIBILITY|Executed [0-9]+ test|e: |FAILURE|What went wrong"
status=${PIPESTATUS[0]}
[ "$status" -eq 0 ] || { echo "--- last lines of $log"; tail -60 "$log"; }
exit "$status"
