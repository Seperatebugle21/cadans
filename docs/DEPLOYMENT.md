# Building and releasing

## On your own computer

You need Java 21 and Python 3.10 or newer.

```sh
python3 tools/build_catalog.py        # food and exercise databases, needed once
```

**Android** (any computer): install Android Studio or the command line tools with platform 37.2, and set `ANDROID_HOME`.

```sh
./gradlew :androidApp:installDebug    # on a connected phone or emulator
./gradlew :androidApp:assembleRelease # androidApp/build/outputs/apk/release/
```

**iOS** (a Mac with Xcode 26):

```sh
brew install xcodegen
cd iosApp && xcodegen generate && open Cadans.xcodeproj
```

Choose your team under Signing for both the app and the widgets. Xcode builds the shared core by itself, which takes a few minutes the first time.

## On GitHub

Every push runs `.github/workflows/ci.yml`:

| Job | What it does | Result to download |
| --- | --- | --- |
| Core and backend | Code style, database access rules, core tests against a real local server, the moderation page | |
| Android | Lint, tests, release build | `cadans-android-apk` |
| Android on an emulator | Installs that build on Android 8 and 17 and uses it | `android-8-emulator`, `android-17-emulator` (pictures) |
| iOS | Builds the app, unit tests, tests through the screen in a simulator | `ios-screens` |
| iOS package | Builds for a real iPhone | `cadans-ios-unsigned-ipa` |
| Shared core on iOS | Runs the core tests on iOS | |
| Secrets and dependencies | Secrets in the history, known leaks in libraries | |

Downloads are at the bottom of a run under *Artifacts*. You have to be signed in to GitHub.

## Installing the Android app

Open the APK on the phone and allow installing from that source. Without your own key it is signed with a **debug key**. That is fine for trying out, but:

- a store does not accept it;
- every build machine has its own debug key, so an update is refused until the old version is removed. **Make a backup in the app first**, because removing the app removes its data.

A key of your own solves both. Make it once and keep it safe, because a lost key cannot be replaced:

```sh
keytool -genkeypair -v -keystore cadans.jks -alias cadans -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 cadans.jks                 # on a Mac: base64 -i cadans.jks
```

Then add these under *Settings, Secrets and variables, Actions, Secrets*:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | The output of `base64` |
| `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` | What you chose |

Google is introducing checks on who made an app, also outside the Play Store: worldwide in 2027. See `RESEARCH.md`.

## Installing the iOS app

The IPA from GitHub is **not signed** and cannot be installed as it is. Your options:

1. Run it from Xcode on your own iPhone with a free Apple ID. The app then stops working after a while and has to be installed again.
2. Sign the IPA with a sideloading tool and your own Apple ID.
3. Join the Apple Developer Program. That is needed for TestFlight and the App Store, and costs money.

With a free Apple ID, HealthKit and the group that the widgets share with the app may not be available. The app then keeps working; the widgets ask you to open the app.

## Turning on accounts and sync

This needs your own Supabase project. The free plan is enough to start.

1. Create a project at [supabase.com](https://supabase.com) and choose a region in the EU.
2. Run `backend/migrations/0001_sync.sql` and then `backend/migrations/0002_social.sql` in the SQL editor, each once.
3. Under *Authentication*: keep e-mail confirmation on and set the minimum password length to 10.
4. Under *Authentication, Emails*: replace the templates *Confirm signup* and *Reset password* with `backend/emails/confirmation.html` and `backend/emails/recovery.html`. The app asks for the code in these e-mails; the standard templates only contain a link and would not work.
5. Add these under *Settings, Secrets and variables, Actions, Variables* on GitHub:

| Variable | Value |
| --- | --- |
| `CADANS_CLOUD_URL` | `https://your-project.supabase.co` |
| `CADANS_CLOUD_KEY` | The publishable (anon) key. Never the service role key. |

The next build has accounts. Without these variables the app says that sync is not set up and works on the device only.

### Moderating

Friends and challenges come together with accounts. Somebody has to read the reports, so do this before you invite people:

1. Create an account in the app.
2. Run this in the SQL editor, with your own address: `insert into app.moderator select id from auth.users where email = 'you@example.com';`
3. Open `admin/index.html` from this repository in a browser. It is one file and does not have to be on a server. Sign in with the address and the public key of your project, and your account.

The page shows open reports, objections and feedback. Look regularly, because nobody gets a message about a new one.

Before many people use it: connect an e-mail provider, because Supabase's own mail service is only meant for testing, and read the list at the end of `PRIVACY.md`.

## Before a store release

- [ ] Trademarks checked, and the package name still right (`BRAND.md`)
- [ ] Own Android key, Apple Developer account
- [ ] Privacy statement on a public address, privacy forms of both stores
- [ ] Declaration for Health Connect in the Play Console
- [ ] Tested on real phones, including reading health data and scanning
- [ ] Texts checked by native speakers
