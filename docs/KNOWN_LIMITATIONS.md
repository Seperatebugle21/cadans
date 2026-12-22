# Known limitations

## Both apps

- **Never run on a real phone.** Everything was tested in simulators and automated tests.
- **Accounts, sync, friends and challenges are switched off** in the builds from GitHub until there is a Supabase project (`DEPLOYMENT.md`). They were tested against a local server.
- **Metric units only.**
- Signing in with Google, Microsoft and others opens the browser instead of the sheet of the phone itself, and needs the app registered with each company. It is tested against a stand-in for GitHub, not yet with a real Google or Microsoft account.
- The food database is a snapshot from 21 December 2026 and is updated together with the app.
- A product that was entered wrongly in Open Food Facts can look believable. See `DATA_SOURCES.md`.
- 917 exercises have no pictures or videos, because no source with clear rights was found.
- Automatic backups are made while the app is open, not at night. On Android the folder has to come from an app that offers folders; Google Drive does not.
- Counting with the camera was only tested with simulated movements and photos. It needs a view from the side and can miss or add a repetition.
- The French and German texts have not been read by a native speaker.
- The age is not verified.
- Friends and challenges only know what the phone sends. Somebody with a modified app can invent results.
- There are no separate groups: the people in a challenge are the group. There is no chat, on purpose.
- News from friends appears when the app is opened. There are no push notifications for it, because those need a server that sends them.
- The moderation page is only in English, and somebody has to look at it. Moderators get no message about a new report.
- The app lock hides the screens, not the widgets and notifications, and it pauses during a workout.

## iPhone

- The package from GitHub is **not signed** and cannot be installed as it is.
- With a free Apple ID the widgets and Apple Health may not work, because Apple limits those rights.
- Reminders are planned 12 days ahead, because iOS keeps at most 64. If you do not open the app for longer, they stop.
- Apple Health does not tell an app that reading was refused. The app can then only say that it found nothing.
- Heart rate variability is SDNN here and RMSSD on Android. The numbers cannot be compared.

## Android

- Without your own key every build is signed differently, so an update needs a removal first. Make a backup before that.
- Health Connect only gives older data after a separate permission.
- Some manufacturers stop apps in the background, which can delay reminders.

## Not built

Recognising exercises or food with the camera, watch apps, and direct connections with watch brands. The apps do not show buttons for them. See `ROADMAP.md`.
