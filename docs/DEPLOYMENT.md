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
| iOS | Builds the app, unit tests, tests through the screen in a simulator | `ios-screens-macos-26` |
| iOS package | Builds for a real iPhone | `cadans-ios-unsigned-ipa` |
| Shared core on iOS | Runs the core tests on iOS | |
| Secrets and dependencies | Secrets in the history, known leaks in libraries | |
| Give out a version | Only when you start it, see [below](#giving-out-a-version) | The page with releases |

Downloads are at the bottom of a run under *Artifacts*. You have to be signed in to GitHub. Other people take the newest version from the [releases](../../../releases/latest), without an account.

## Giving out a version

Friends always find the newest version at the same place, and the app tells them when there is a new one. That place only changes when you do this:

1. **Raise the version** in three places: `CADANS_VERSION` in `gradle.properties`, `MARKETING_VERSION` in `iosApp/project.yml`, and a few lines about what is new at the top of `i18n/news.psv`. A test checks that they agree. Every version that you give out needs a number of its own, because SideStore and others only compare that.
2. Push, and wait until the whole run is green.
3. Under *Actions, CI, Run workflow*, fill in `release` as *only* and the number of that run as *run*. The number is in the address of the run.

The job takes the IPA and the APK of exactly that run, so what was tested is what people get. It refuses a run with a test that failed, an APK without your own key, and another build with a version that was given out before. It makes these files:

| File | For |
| --- | --- |
| `cadans.ipa`, `cadans.apk` | The apps |
| `source.json` | AltStore, SideStore, Flare Store, ESign, Feather and others that read the format of AltStore |
| `scarlet.json` | Scarlet |
| `cadans.json` | The app itself, to see whether there is something newer |

`https://github.com/Seperatebugle21/cadans/releases/latest/download/source.json` stays the same for every version, so somebody adds the source once.

### The page for friends

`docs/index.html` is one page in four languages with both downloads, how to install them, the source, and the film. Turn it on once: *Settings, Pages, Deploy from a branch*, choose the branch and the folder `/docs`, and save. It is free for a public repository. Then run the release job once more with the same run: it puts the address of the page in `cadans.json`, and the button in the app goes there. Until then that button goes to the page with releases.


## Installing the Android app

Open the APK on the phone and allow installing from that source. Without your own key it is signed with a **debug key**. That is fine for trying out, but:

- a store does not accept it;
- every build machine has its own debug key, so an update is refused until the old version is removed. **Make a backup in the app first**, because removing the app removes its data.

A key of your own solves both. Make it once:

```sh
tools/android_key.sh new cadans-android-key.txt
```

The file holds one long line: the password and the key. Then:

1. On GitHub, open the repository, then *Settings, Secrets and variables, Actions, New repository secret*.
2. Name: `ANDROID_SIGNING_KEY`. Value: the whole line from the file.
3. Keep the file somewhere safe and private, such as a password manager. **Whoever has it can make an update of the app, and a lost key cannot be replaced.** Never put it in the repository.

From the next build on, every APK installs over the one before it. Who has an APK from before the key removes the app one last time, after a backup. Without the secret the build still works, with a debug key and a warning on the page of the build. The build also says with which key the APK is signed, so that you can compare two builds.

Google is introducing checks on who made an app, also outside the Play Store: worldwide in 2027. See `RESEARCH.md`.

## Installing the iOS app

The IPA from GitHub is **not signed** and cannot be installed as it is. Your options:

1. Run it from Xcode on your own iPhone with a free Apple ID. The app then stops working after a while and has to be installed again.
2. Sign the IPA with a sideloading tool and your own Apple ID or certificate. Add the [source](#giving-out-a-version) to that tool, and it offers new versions by itself. The page for friends has a button for the tools that can be opened with a link, and the address to copy for the others.
3. Join the Apple Developer Program. That is needed for TestFlight and the App Store, and costs money.

The IPA carries a list of what the app may do: read Apple Health, and share data with its widgets. Let your tool keep these (often called *entitlements* or *app groups*). When it leaves the app group out, the app and its widgets try the keychain that both share. When the signature has neither, the app keeps working, but the widgets stay empty and say that the app has to be signed again.

## Turning on accounts, sync, friends and challenges

This needs your own Supabase project. The free plan is enough to start, and there is no server to look after.

1. Create a project at [supabase.com](https://supabase.com). Choose Frankfurt or another region in the EU, let it make a strong database password, and keep the *Data API* on.
2. Open the *SQL Editor*. Paste all of [`0001_sync.sql`](../backend/migrations/0001_sync.sql) and run it. Then do the same with [`0002_social.sql`](../backend/migrations/0002_social.sql), [`0003_together.sql`](../backend/migrations/0003_together.sql), [`0004_growing.sql`](../backend/migrations/0004_growing.sql), [`0005_admin.sql`](../backend/migrations/0005_admin.sql), [`0006_code.sql`](../backend/migrations/0006_code.sql), [`0007_products.sql`](../backend/migrations/0007_products.sql) and [`0008_routines.sql`](../backend/migrations/0008_routines.sql). Each may run only once, in this order. When the editor asks about Row Level Security, choose *Run and enable RLS*. The files turn it on themselves as well, which the editor does not see, and a second time does no harm. Afterwards `select count(*), count(*) filter (where rowsecurity) from pg_tables where schemaname in ('app', 'public')` shows 34 twice.
3. Under *Authentication, Sign In / Providers*, open *Email* and set the minimum password length to 10. Turn **Confirm email** off, or keep it on and connect a mail service first, see [below](#later-e-mail).
4. Copy the project URL and the **publishable** key (`sb_publishable_…`) from *Connect* or *Settings, API Keys*.
5. On GitHub, add these under *Settings, Secrets and variables, Actions, **Variables***:

| Variable | Value |
| --- | --- |
| `CADANS_CLOUD_URL` | `https://your-project.supabase.co`, with or without `/rest/v1/` at the end |
| `CADANS_CLOUD_KEY` | The publishable key. Never the secret or `service_role` key. |

Every build then also looks at your server from outside, under *The real server*: whether the files were run, whether strangers are kept out, which ways of signing in are on, and whether the browser returns to the app afterwards. It makes no account and changes no data. It cannot see whether the mail service works. The same on your own computer: `python3 tools/check_server.py`.

The next build has accounts, friends and challenges. Without these variables the app hides them and works on the device only.

### When a new version brings a new file

A project that ran the first files before only needs the new one, in the same way. Nothing in the data changes. Run the files that you do not have yet in the order of their numbers:

| File | Adds | Until it has run |
| --- | --- | --- |
| `0004_growing.sql` | A goal in a challenge that goes up | The app does not offer such a goal |
| `0005_admin.sql` | The developer pages for admins, and a way to answer feedback | *Settings, Developer* only says that this file is missing |
| `0006_code.sql` | A code by e-mail on a new phone, and challenges in seconds | A new phone asks for the recovery code, and the app does not offer seconds |
| `0007_products.sql` | Products that people add for everybody, encouragements, word that a friend finished a challenge, one notification for admins, and a code to delete an account | These are not offered, and an account is deleted after a warning only |
| `0008_routines.sql` | Sending a routine to a friend, and codes for friends that work for five minutes | The app does not offer sending a routine, and a code works for seven days |

Everything else keeps working, and *The real server* gives a warning.

### Signing in with Google, Microsoft and others

The app asks the server which of these are on, and shows a button for each. So this works at once, without a new build. It knows Google, Microsoft, Apple, Facebook, Discord and GitHub. You need none of them: signing in with an e-mail address always works. Turn on only what you want, for example just Google. A company that stays off gets no button.

1. Under *Authentication, URL Configuration*, add `cadans://login` to the redirect URLs. Without it the browser does not come back to the app.
2. Register the app with the company. Each asks where to go after signing in: `https://your-project.supabase.co/auth/v1/callback`.
   - **Google**: make a project in the [Google Cloud console](https://console.cloud.google.com), fill in *Google Auth Platform*, and create a client of the type *Web application*. Then choose *Publish app* under *Audience*, because until then only test users can sign in.
   - **Microsoft**: register an app in [Microsoft Entra](https://entra.microsoft.com), for accounts of any organisation and personal accounts. Then create a client secret, and write down when it expires.
   - **Apple** needs a paid Apple Developer account.
3. In Supabase, under *Authentication, Sign In / Providers*, turn the company on and paste the client ID and the secret. They belong nowhere else, and certainly not in this repository.

When Google says *Error 400: redirect_uri_mismatch*, the address of step 2 is not on the list of that client. It belongs under *Authorized redirect URIs*, not under the JavaScript origins, without `/rest/v1/` and without a slash at the end. The client has to be the one whose ID is in Supabase. A change can take from a few minutes to a few hours.

Somebody who signs in this way needs no password and no confirmation. On a new phone the app still asks for a code from an e-mail, because that opens the encrypted data. Two ways of signing in with the same confirmed address lead to the same account.

### Later: e-mail

Step 3 turns confirmation off because Supabase's own mail service only writes to members of your team, and new free projects cannot change its texts. What that means until you connect a mail service:

- a forgotten password cannot be replaced;
- somebody can make an account with an address that is not theirs;
- nobody gets a code for a new phone. *Use my recovery code* still works there, and the code stands under *Account* on the old phone.

So connect one before you let in people you do not know. Under *Authentication, Emails, SMTP Settings*, fill in the details of a provider. A separate Gmail account with an app password is free and enough for a small group: `smtp.gmail.com`, port 465, the address as user name and sender. Everybody who signs up sees that address. Then paste these over the templates under *Authentication, Emails, Templates*, and turn **Confirm email** on again:

| Template | File | When |
| --- | --- | --- |
| *Confirm signup* | [`confirmation.html`](../backend/emails/confirmation.html) | A new account |
| *Magic Link* | [`code.html`](../backend/emails/code.html) | A new phone, and deleting an account |
| *Reset password* | [`recovery.html`](../backend/emails/recovery.html) | A forgotten password |

The app asks for the code in these e-mails. The standard templates only contain a link and would not work.

Give all three the subject `Cadans: {{ .Token }}`. The code then already stands in the notification. The name before the address comes from *Sender name* in the SMTP settings, and the round picture next to it is the profile picture of the Gmail account.

`tools/make_emails.py` makes these files. They load nothing from the internet, so no program for e-mail blocks a picture and nobody can see whether they were read.

A code now opens somebody's data, so make guessing harder: under *Authentication, Sign In / Providers, Email*, set the *Email OTP Expiration* to 900 seconds and the *Email OTP Length* to 8. Keep *Secure email change* on.

### The keys that the server keeps

With a code by e-mail the server holds a copy of each key, in `app.kept_key`. It is locked with a secret in Supabase Vault with the name `cadans_kept_keys`. Never change or remove that secret: every copy would be lost, and people would need their recovery code. When you move to another project, take the vault along, or remove the rows in `app.kept_key`. The app then makes new copies for who turns it on again.

### Moderating

Friends and challenges come together with accounts. Somebody has to read the reports, so do this before you invite people:

1. Create an account in the app.
2. Run this in the SQL editor, with your own address: `insert into app.moderator select id from auth.users where email = 'you@example.com';`
3. Open *Settings* in the app. *Developer* stands at the bottom, only for you.

| Page | What it is for |
| --- | --- |
| Reports | What somebody reported, with the text or photo as it was. Delete the message, warn, take the name away, suspend, or nothing wrong. The person reads your reason and can object. Objections stand below. |
| Feedback from people | What came in through *Send feedback*, with an address when somebody wants an answer |
| Products that people added | Name, brand, barcode and values. Compare them with a photo or the shop, correct them, and approve or refuse. An approved one reaches every phone, and goes into the next build. |
| Everybody with an account | Search by name or address. Dates, number of devices and size of the encrypted data, never what is in it. |
| Let somebody back in | For somebody who gets no e-mail: they can sign in one time without a code, for a day, and keep everything. For somebody who chose the recovery code and lost it: they start again, and **what stood on the server goes away for good**. Friends and challenges stay. The app says which of the two it is. Make sure first that it is really them. |
| The server | How many people, posts and files, and how full it is |

The server checks at every request whether somebody is in `app.moderator`, so a changed app gets nothing more. Everything an admin does is written down in `app.decision` or `app.help`.

`admin/index.html` from this repository does the reports, objections and feedback in a browser too.

When something waits, the app of an admin gives **one** notification. What comes in after that adds nothing while you have not looked. After six hours without a look it reminds you once more, not at night. The same goes for trouble with the server: errors for ten minutes, a file that was not run, or 80% of the free space used.

Before many people use it: connect a mail service, see above, and read the list at the end of `PRIVACY.md`.

## Before a store release

- [ ] Trademarks checked, and the package name still right (`BRAND.md`)
- [ ] Own Android key, Apple Developer account
- [ ] Privacy statement on a public address, privacy forms of both stores
- [ ] Declaration for Health Connect in the Play Console
- [ ] Tested on real phones, including reading health data and scanning
- [ ] Texts checked by native speakers
