# Known limitations

## Both apps

- **Never run on a real phone.** Everything was tested in simulators and automated tests.
- **Accounts and sync are switched off** in the builds from GitHub until there is a Supabase project (`DEPLOYMENT.md`). They were tested against a local server.
- **Metric units only.**
- Signing in works with e-mail and password. Apple and Google are not connected yet.
- The food database is a snapshot from 21 December 2026 and is updated together with the app.
- A product that was entered wrongly in Open Food Facts can look believable. See `DATA_SOURCES.md`.
- 917 exercises have no pictures or videos, because no source with clear rights was found.
- Counting with the camera was only tested with simulated movements and photos. It needs a view from the side and can miss or add a repetition.
- The French and German texts have not been read by a native speaker.
- The age is not verified.
- The app lock hides the screens, not the widgets and notifications, and it pauses during a workout.

## iPhone

- The package from GitHub is **not signed** and cannot be installed as it is.
- With a free Apple ID the widgets and Apple Health may not work, because Apple limits those rights.
- Reminders are planned 14 days ahead. If you do not open the app for longer, they stop.
- Apple Health does not tell an app that reading was refused. The app can then only say that it found nothing.
- Heart rate variability is SDNN here and RMSSD on Android. The numbers cannot be compared.

## Android

- Without your own key every build is signed differently, so an update needs a removal first. Make a backup before that.
- Health Connect only gives older data after a separate permission.
- Some manufacturers stop apps in the background, which can delay reminders.

## Not built

Social features, moderation, recognising exercises or food with the camera, watch apps, direct connections with watch brands, an admin page and a feedback system. The apps do not show buttons for them. See `ROADMAP.md`.
