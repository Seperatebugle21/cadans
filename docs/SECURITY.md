# Security

## What is protected, and how

| Situation | Protection |
| --- | --- |
| Someone gets a copy of the tables | Synced data is only there as ciphertext (AES-256-GCM). Even the kind of item is hidden: keys are an HMAC. Visible are the e-mail address, device names, times and sizes. Whoever controls the whole server gets further, see *Keys*. |
| A user tries to read someone else's data | Row level security in the database, tested with 374 checks |
| A stranger looks for people | There is no search. A friendship needs a one-time code (10 characters, valid for 5 minutes, stored as a hash) and a yes from both sides. Tries are limited. |
| Somebody writes code into a name or a report | Names cannot contain control characters, and the moderation page only ever shows text as text. A test tries this. |
| A photo tells where somebody lives | The place, the time and the kind of phone are taken out before sending. Tests with a photo and a video that hold a place check this. |
| Somebody guesses the address of a photo | Files are private, with a random name. The server checks who is asking each time; the address of a video works for one hour. |
| Somebody floods friends with posts | Limits for each day, and the same text only twice |
| Someone steals a backup file | Encrypted with a password of at least 10 characters (PBKDF2-HMAC-SHA256, 600,000 rounds). For automatic backups the phone keeps the key made from the password, not the password. |
| Someone takes the session from the phone | Tokens and keys are in the iOS keychain or behind the Android Keystore |
| Ciphertext is moved or swapped | Every ciphertext is bound to its own key, so it cannot be opened in another place |
| Somebody with an open phone or a stolen password deletes an account | Deleting needs a code from an e-mail. Without the mailbox it takes three days. |
| Somebody sends nonsense as a product | An admin looks at each one first. Numbers that cannot be true are refused, and there is a limit for each day. |
| A friend sends a routine with nonsense or something harmful in it | The server checks the size and that the two are friends. The app reads only names, exercises, sets and rest, with a limit on each, and saves nothing before somebody says yes. |
| Somebody without the owner makes an update of the app | Android only installs an APK that is signed with the same key. That key is in a secret on GitHub and with the owner, never in the repository. |
| Somebody puts a false new version in front of people | The app only asks the releases of this repository, over HTTPS, and never installs anything by itself. Android refuses an APK with another key. Whoever gets into the GitHub account could give out a false IPA. |
| A report about a fault tells something about somebody | Only the name of the error, the place in the code, the page, the kind of phone and the versions are kept. The words of an error are left out, because they can hold what somebody typed. A test puts such words in an error and looks for them in the report. Nothing is sent before somebody taps the button. |
| Somebody asks Siri on a locked phone | iOS first asks for the owner, for every question to Coach. Whoever turned on the lock of the app can also keep Siri silent. |
| A secret ends up in the repository | gitleaks scans the whole history on every push |
| A library has a known leak | `tools/check_dependencies.py` checks every shipped library on every push |

## Keys

1. The first device makes a random data key of 256 bits.
2. That key is locked with a recovery code of 24 characters (120 random bits) and stored on the server.
3. The server also keeps a copy of the key in `app.kept_key`, locked with a secret that stands apart in Supabase Vault.
4. A new device gets that copy after a code from an e-mail. The server only gives it to a session that such a code opened less than 15 minutes ago. A password alone, or signing in with Google, is not enough. The recovery code works too.

**Whoever runs the server can open the copy, and with it the data.** So the data is not end-to-end encrypted for who uses a code by e-mail. This was chosen because people lose a recovery code. What it still protects against: other users, a leaked copy of the tables without the vault, and a stolen password without the mailbox.

*Account, Code by e-mail on a new device* turns it off. The server then forgets its copy, and only the recovery code or a device that is signed in opens the data. Accounts from before this existed have no copy until their owner says yes to the question in the app.

## Not covered

- **Friends, posts and challenges are not end-to-end encrypted.** Names, minutes, daily totals, posts, photos and videos are readable on the server. The app says so before somebody joins.
- The results in a challenge come from the phone. There are limits for each day and week and a mark for what was entered by hand, but somebody with a modified app can send invented numbers.
- Somebody who may see a post can take a picture of the screen.
- Photos and videos are not checked automatically. A moderator only sees them after a report.
- Whoever can read somebody's e-mail gets into the account and its data, as with most apps. Turn the code by e-mail off if you do not want that.
- An admin can let somebody in who gets no e-mail. That person then needs only the password or Google, one time within a day, and sees everything. So whoever convinces an admin and has the password gets the data. When the server has no copy of the key, letting in removes the old key and the data under it, and opens nothing.
- The list of shared products can be read by everybody, also without an account. It holds nothing about who added them.
- An admin who is careless with their own account gives away the developer pages. They show addresses and names, never encrypted data. What admins do is written down.
- The moderation page signs in with e-mail and password, without a second factor.
- Someone with an unlocked phone sees everything, unless the app lock is on (*Settings, App lock*). It asks for a fingerprint, face or phone code at the start and after a minute away, and hides the app in the overview of open apps. The phone does the check; the app never sees the fingerprint. Widgets and notifications stay visible.
- The database on the phone is not encrypted by the app. It relies on the encryption of iOS and Android, which needs a screen lock. The app data is left out of iCloud and Google backups.
- The unencrypted export is readable for everyone who gets the file. The app says so.
- No outside party has tested the security.

## Secrets in this project

None are in the repository. The build reads them from GitHub Secrets (`DEPLOYMENT.md`). The job that gives out a version has the right to write to the repository, starts only by hand, and does not run code from the packages. The password in `backend/compose.yml` is only for the local test server.

## Reporting a problem

Use "Report a vulnerability" under the Security tab of the GitHub repository, not a public issue. The owner has to switch this on in the repository settings.
