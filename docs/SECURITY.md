# Security

## What is protected, and how

| Situation | Protection |
| --- | --- |
| Someone breaks into the server | Synced data is only there as ciphertext (AES-256-GCM). Even the kind of item is hidden: keys are an HMAC. Visible are the e-mail address, device names, times and sizes. |
| A user tries to read someone else's data | Row level security in the database, tested with 184 checks |
| A stranger looks for people | There is no search. A friendship needs a one-time code (10 characters, valid for 7 days, stored as a hash) and a yes from both sides. Tries are limited. |
| Somebody writes code into a name or a report | Names cannot contain control characters, and the moderation page only ever shows text as text. A test tries this. |
| A photo tells where somebody lives | The place, the time and the kind of phone are taken out before sending. Tests with a photo and a video that hold a place check this. |
| Somebody guesses the address of a photo | Files are private, with a random name. The server checks who is asking each time; the address of a video works for one hour. |
| Somebody floods friends with posts | Limits for each day, and the same text only twice |
| Someone steals a backup file | Encrypted with a password of at least 10 characters (PBKDF2-HMAC-SHA256, 600,000 rounds). For automatic backups the phone keeps the key made from the password, not the password. |
| Someone takes the session from the phone | Tokens and keys are in the iOS keychain or behind the Android Keystore |
| Ciphertext is moved or swapped | Every ciphertext is bound to its own key, so it cannot be opened in another place |
| A secret ends up in the repository | gitleaks scans the whole history on every push |
| A library has a known leak | `tools/check_dependencies.py` checks every shipped library on every push |

## Keys

1. The first device makes a random data key of 256 bits.
2. That key is locked with a recovery code of 24 characters (120 random bits) and stored on the server.
3. A new device needs the code to unlock it.

Nobody can recover the data without the code or a device that is signed in. This is on purpose.

## Not covered

- **Friends, posts and challenges are not end-to-end encrypted.** Names, minutes, daily totals, posts, photos and videos are readable on the server. The app says so before somebody joins.
- The results in a challenge come from the phone. There are limits for each day and week and a mark for what was entered by hand, but somebody with a modified app can send invented numbers.
- Somebody who may see a post can take a picture of the screen.
- Photos and videos are not checked automatically. A moderator only sees them after a report.
- An admin can let somebody in who lost the recovery code. That removes the old key and the data under it, and opens nothing. Whoever convinces an admin and also has the mailbox or the password gets the account with its friends, not the old data.
- An admin who is careless with their own account gives away the developer pages. They show addresses and names, never encrypted data. What admins do is written down.
- The moderation page signs in with e-mail and password, without a second factor.
- Someone with an unlocked phone sees everything, unless the app lock is on (*Settings, App lock*). It asks for a fingerprint, face or phone code at the start and after a minute away, and hides the app in the overview of open apps. The phone does the check; the app never sees the fingerprint. Widgets and notifications stay visible.
- The database on the phone is not encrypted by the app. It relies on the encryption of iOS and Android, which needs a screen lock. The app data is left out of iCloud and Google backups.
- The unencrypted export is readable for everyone who gets the file. The app says so.
- No outside party has tested the security.

## Secrets in this project

None are in the repository. The build reads them from GitHub Secrets (`DEPLOYMENT.md`). The password in `backend/compose.yml` is only for the local test server.

## Reporting a problem

Use "Report a vulnerability" under the Security tab of the GitHub repository, not a public issue. The owner has to switch this on in the repository settings.
