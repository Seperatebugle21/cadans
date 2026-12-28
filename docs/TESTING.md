# Testing

Every push runs everything below on GitHub. With `[iphone]` or `[android]` in the message of a commit the tests of the other app are left out, and `[pictures]` also puts small pictures of the screens in the log. GitHub often has too few Macs, so `[iphone]` asks for two kinds (macOS 26 and macOS 15) and the first one that is free gives the answer. The tests that go through the screens are in three parts next to each other: friends and coach, a tour of every screen, and everything else. The package for the iPhone is always made next to its tests, and the Mac that has it first delivers it. A slow virtual iPhone sometimes loses a tap, so a test through the screens that fails gets one more go. The run then carries a warning with the name of that test, and one that fails twice fails the run. A job that got no Mac at all ends as *cancelled*, which says nothing about the app. The Macs come with iOS 26.2 and 26.5. All tests, or one of them, can also run on iOS 18: start the workflow by hand with `screens` and `18`. The oldest iOS that the app allows is 17, and it was **never tried there**. The current result is in `PROJECT_STATUS.md` and under *Actions*.

| What | Command | Covers |
| --- | --- | --- |
| Core rules | `./gradlew :shared:jvmTest` | Calculations, texts in four languages, storage, sync, food database, labels and recipes in many shapes, and whether the coach understands every sentence for Siri |
| The same on iOS | `./gradlew :shared:iosSimulatorArm64Test` (Mac) | Rules that do not need files |
| Database access | `backend/local.sh up && backend/local.sh test` | 374 checks, including attempts to reach another person's data, guess friend codes and go over limits |
| Moderation page | `node backend/tests/admin.cjs` | A report, a suspension, an objection and feedback in a real browser, and code in a name that must not run |
| Core against a real server | `CADANS_TEST_SERVER=http://localhost:54321 ./gradlew :shared:jvmTest` | Account, codes by e-mail, sync between two devices, conflicts, full storage, speed, friends, groups, posts with files, challenges, blocking, and what an admin can and cannot do |
| Android | `./gradlew :androidApp:testDebugUnitTest :androidApp:lintDebug` | Screens and whole flows, run with Robolectric |
| iOS | `xcodebuild test`, see `ci.yml` | Core inside the app, storage, reminders, flows in a simulator, and a real workout in the Health app of that simulator |
| A page that breaks, and the app that stops | Part of the tests above, on both | A page is made to fail: it has to say so, the other pages have to go on, and it has to work again after a second try. After a stop the app has to ask once, and the report may hold nothing that somebody filled in. |
| Giving out a version | `python3 tools/test_release.py` | The files of a release made from a small IPA and APK: what the signing tools need to read, the rights that the IPA asks, and the same news in four languages |
| The page for friends | `node tools/test_page.cjs` | In a real browser: four languages from a small phone to a large screen, both downloads, copying the source, the film, without internet and without JavaScript |
| Android on an emulator | `python3 tools/try_android.py app.apk pictures/` | The released app on Android 8 and 17: introduction, a workout that is interrupted, notifications, camera, food and the app lock. Before that `:androidApp:connectedDebugAndroidTest`: a photo and a video lose their place, a body is found in a photo, and a label is read from a picture. |
| The real server | `python3 tools/check_server.py` | From outside, without an account: is the database complete and closed to strangers, does signing in work, and does the browser return to the app |
| The photo of a plate | `tools/plate/measure.py` | Not on every push: how good the models are on weighed plates and on photos from the internet. The numbers are in `AI_MODELS.md`. On every push both apps read one photo and have to come to the answer that was measured. |
| Code style | `./gradlew ktlint` | |
| Security | `python3 tools/check_dependencies.py` | Known leaks in shipped libraries |

## Many people at once

`node backend/tests/load.cjs 200 5` lets 200 people do the same thing at the same moment, five times: send 20 encrypted items, get the new ones, share an activity and look at their friends. Measured on 22 December 2026 on one machine with 4 cores that ran the server, the database and the test together:

| People | Requests a second | Half within | 95% within | Failed |
| --- | --- | --- | --- | --- |
| 20 | 470 | 30 to 50 ms | 50 to 100 ms | 0 of 400 |
| 200 | 440 to 450 | 220 to 410 ms | 0.7 to 1.4 s | 0 of 4000 |

200 people who sign up within the same second are too many for the local sign-in server: part of them gets an error and has to try again.

## Screens

Both apps have a test that opens every screen with sample data, in light and dark, with large text, and on Android also on a tablet. The pictures are attached to the build (`android-screens-and-reports`, `ios-screens-macos-26`), so a layout fault can be seen. On iOS every screen also goes through Apple's accessibility audit.

Sample data only exists in test code and debug builds. Release builds do not contain it. `-products` adds two products from `androidApp/src/test/resources/products.json` that were looked up before, so that a test needs no internet.

## A fault that does not always happen

Under *Actions, CI, Run workflow* one test of the iPhone screens can be repeated: `only` is its name, such as `CoachTests/testTheCoachKnowsTheDayAndAnswers`, and `times` how often. With the word `package` as `only` it makes just the app of the iPhone, for when no Mac was free for it. The word `apps` makes the apps of both phones, with every test that needs no iPhone. That takes about half an hour, and such a run can be given out. The tests through the screens of the iPhone take much longer, so they run next to it: `unit`, `FlowTests`, `SocialTests`, `CoachTests` and `ScreenTests`. When the app stops, `tools/crashes.py` prints the report of macOS. When it no longer answers, `tools/hangs.py` prints what the main thread was doing.

## Not tested

- Real phones. The owner has both apps on a phone, but no test runs there.
- The source inside AltStore, SideStore, Flare Store, ESign, Feather and Scarlet. It follows how they read a source, but no test runs in those apps.
- Reading health data while the app is closed. Phones decide when that happens. The tests check that it is planned and what it does, not how often a phone lets it.
- Siri itself. The simulator checks that the sentences are in the app and that the answer is right, not that Siri hears them.
- Health data from a real watch, scanning or photographing a plate with a real camera, and reminders over several days. Counting was tried on videos of real people (`AI_MODELS.md`), not with the camera of a phone.
- Accounts, friends and files on the hosted Supabase project. Only its settings are checked from outside.
- Load on a hosted Supabase project. The numbers above come from a small local server.
- TalkBack and VoiceOver by a person who uses them.
