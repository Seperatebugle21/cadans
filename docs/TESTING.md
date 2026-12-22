# Testing

Every push runs everything below on GitHub. The current result is in `PROJECT_STATUS.md` and under *Actions*.

| What | Command | Covers |
| --- | --- | --- |
| Core rules | `./gradlew :shared:jvmTest` | Calculations, texts in four languages, storage, sync, food database |
| The same on iOS | `./gradlew :shared:iosSimulatorArm64Test` (Mac) | Rules that do not need files |
| Database access | `backend/local.sh up && backend/local.sh test` | 40 checks, including attempts to reach another person's data |
| Core against a real server | `CADANS_TEST_SERVER=http://localhost:54321 ./gradlew :shared:jvmTest` | Account, codes by e-mail, sync between two devices, conflicts, full storage, speed |
| Android | `./gradlew :androidApp:testDebugUnitTest :androidApp:lintDebug` | Screens and whole flows, run with Robolectric |
| iOS | `xcodebuild test`, see `ci.yml` | Core inside the app, storage, reminders, and flows in a simulator |
| Code style | `./gradlew ktlint` | |
| Security | `python3 tools/check_dependencies.py` | Known leaks in shipped libraries |

## Screens

Both apps have a test that opens every screen with sample data, in light and dark, with large text, and on Android also on a tablet. The pictures are attached to the build (`android-screens-and-reports`, `ios-screens`), so a layout fault can be seen. On iOS every screen also goes through Apple's accessibility audit.

Sample data only exists in test code and debug builds. Release builds do not contain it.

## Not tested

- Real phones. The apps have only run in simulators and in Robolectric.
- Health data from a real watch, scanning with a real camera, and reminders over several days.
- Many users at once. One user with parallel uploads is tested, a loaded server is not.
- TalkBack and VoiceOver by a person who uses them.
