# Known limitations

## Both apps

- **Hardly used on a real phone.** The owner has the iPhone app on a phone; the Android app was never on one. Almost everything was only tested in simulators and automated tests.
- **Accounts, sync, friends and challenges were only tested against a local server.** The builds use a real one since 22 December 2026. Signing in with Google works there; sync, friends and photos still have to be tried.
- Somebody who signs up needs a code from an e-mail. Supabase itself only writes to members of the project's team, so other people need a mail service first (`DEPLOYMENT.md`), or have to sign in with Google.
- **Metric units only.**
- **The coach is not a chatbot.** It knows about 45 subjects and recognises them by words, so an unusual sentence can be misunderstood. It does not remember the question before. No doctor or dietitian has read its texts.
- A calorie goal can go below the advice, but not below 1,200 kcal (or resting energy, if that is less), and not under 18, during pregnancy or breastfeeding, or when underweight. More than 10,000 kcal is refused as a typing mistake.
- With years of health data, the first sync takes a while and uses about 9 of the 20 MB of an account after ten years (an estimate).
- Signing in with Google, Microsoft and others opens the browser instead of the sheet of the phone itself, and needs the app registered with each company. It works with Google on the real server. The others were only tested against a stand-in.
- The food database is a snapshot from 21 December 2026 and is updated together with the app.
- A product that was entered wrongly in Open Food Facts can look believable. See `DATA_SOURCES.md`.
- A scanned product only shows what volunteers filled in. The texts and the fixed warning say so, but the app cannot know what is missing. **Never rely on it with an allergy.** The coach leaves out allergens from its own meal ideas, not from foods you ate before with an unclear name.
- Ingredients stand in the language somebody typed them in. A question such as "is there pork in it" can then miss a word, and the answer says so.
- 917 exercises have no pictures or videos, because no source with clear rights was found.
- Automatic backups are made while the app is open, not at night. On Android the folder has to come from an app that offers folders; Google Drive does not.
- Counting with the camera was only tested with simulated movements and photos. It needs a view from the side and can miss or add a repetition.
- The French and German texts have not been read by a native speaker.
- The age is not verified.
- Friends and challenges only know what the phone sends. Somebody with a modified app can invent results.
- There is no chat, on purpose.
- News from friends is not pushed. The app looks for it in the background, about once an hour at most, and the phone can wait longer. Real push notifications need a paid Apple account and a service that sends them.
- Videos are at most 30 seconds. Photos and videos have not been sent to a hosted server yet, only to a local one.
- Photos and videos are not possible under 18.
- Proof in a challenge can be faked. Only the other people in it can judge it.
- The free Supabase plan has 1 GB for files. With many videos that fills up.
- The moderation page is only in English, and somebody has to look at it. Moderators get no message about a new report.
- The app lock hides the screens, not the widgets and notifications, and it pauses during a workout.

## iPhone

- The package from GitHub is **not signed** and cannot be installed as it is.
- With a free Apple ID the widgets and Apple Health may not work, because Apple limits those rights.
- Reminders are planned 12 days ahead, because iOS keeps at most 64. If you do not open the app for longer, they stop.
- The language model of the phone is used for questions that the coach does not know (iOS 26 with Apple Intelligence). **What it answers was never checked**, because the virtual iPhones do not have it.
- Reading the whole history was never tried with years of real data from a watch. Heart rate variability older than three months becomes one average a day.
- Apple Health does not tell an app that reading was refused. The app can then only say that it found nothing.
- News from friends only shows as a notification when iOS lets the app look for it. That happens less with a low battery, and not at all after somebody swipes the app away.
- Heart rate variability is SDNN here and RMSSD on Android. The numbers cannot be compared.

## Android

- Without your own key every build is signed differently, so an update needs a removal first. Make a backup before that.
- While the camera counts, the points on the body wander a little from picture to picture: up to 8% of the picture in a test with one photo. Google's own version does the same.
- Health Connect only gives data from before the last 30 days after a separate permission, and older versions of it not at all. Only the 200 newest activities get their distance and energy.
- Some manufacturers stop apps in the background, which can delay reminders.

## Not built

Recognising exercises or food with the camera, watch apps, and direct connections with watch brands. The apps do not show buttons for them. See `ROADMAP.md`.
