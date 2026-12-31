# Project status

Last updated on 31 December 2026. The newest version that was given out is 0.3.0 (173). Version 0.3.1 (183) is built.

**Phase:** a first version of both apps. Everything below under *Works* is built, connected to storage and covered by automatic tests. The owner uses both apps on phones. What came with the last round was not on a phone yet.

## Works

"Tested" means that an automatic test runs it on every push. How is in [TESTING](docs/TESTING.md).

| Part | Android | iPhone |
| --- | --- | --- |
| Introduction with questions that depend on age and goals | Tested | Tested |
| Home screen that arranges itself, or as you like it | Tested | Tested |
| Training: exercises, a plan by muscles, intensity, length and days, routines, fixed days and skipping, workout, rest timer, records, progress | Tested | Tested |
| A moving drawing and a short explanation for each of the 2569 exercises | Tested | Tested |
| Guided sessions with a drawing, a timer and a voice | Tested, the voice never heard on a real phone | Tested, the voice never heard on a real phone |
| Sending a routine to a friend | Tested against a local server, never between two real phones | Same core, own screens tested with a stand-in server |
| Small sounds in a workout, with an icon to turn them off | Tested, never heard on a real phone | Tested, never heard on a real phone |
| Records of push-ups, plank, squats and pull-ups, by camera or by hand | Tested | Tested |
| Progress: what the coach sees, records with a pin, charts for each exercise, this month next to the last, body measurements | Tested | Tested |
| Filling in a training afterwards: a routine, something new, only a name with muscles, or one exercise | Tested | Tested |
| The muscles of a day and of some weeks, and what to train today | Tested | Tested |
| A page for each day of this week with everything to do | Tested | Tested |
| Seconds instead of repetitions. The timer starts by itself after the rest, and the rest starts by itself after the timer | Tested | Tested |
| A programme of some weeks towards one goal, such as a first pull-up or three minutes of plank | Tested | Tested |
| Own records for any exercise, and a party when one is broken | Tested | Tested |
| Own repetitions for a challenge in the training of that day | Tested | Tested |
| Trainings in Apple Health and Fitness, with time and energy | Not built for Health Connect | Tested in the simulator, never with a heart rate sensor |
| Food: search, barcode, recipes, saved meals, meals that fit the day, planning, shopping list, nutrients | Tested | Tested |
| Values from a photo of a label | Tested with labels in many shapes and with text from 947 real photos. Never with the camera of a phone | The same |
| A photo of the plate: what lies on it, how much, how many pieces and the kcal | The same photo gives the expected answer in a test. How good it is was measured on 505 weighed plates and 231 photos from the internet, see [AI_MODELS](docs/AI_MODELS.md). **Never with the camera of a phone** | The same |
| A recipe from a link or from pasted ingredients | Tested with saved pages, not with sites that change | The same core, own screen tested |
| A menu for the week, with the shopping list | Tested | Tested |
| Sleep, measurements, check-in, recovery, activities, reports | Tested | Tested |
| A map of tired and ready muscles | Tested | Tested |
| A page about each activity: map of the route, laps, heart rate, zones, and what the coach thinks of it | Tested with made-up routes, never with a real watch. The map behind the route was never loaded in a test. | Tested with made-up routes, never with a real watch |
| A page about each night: phases, heart rate, breathing, oxygen, temperature, and a few words from the coach | Tested with made-up nights, never with a real watch | Tested with made-up nights, never with a real watch |
| Milestones: a weight, a lift or a distance to reach, with or without a day | Tested | Tested |
| Coach with fixed rules: advice for today, analysis, answers to questions, permissions, memory and proposals | Tested | Tested |
| Asking the coach without opening the app | Questions behind the icon, read aloud. Tested, never heard on a real phone. The assistant of Google does not take own questions from apps outside the Play Store. | Through Siri in four languages, also with the app lock on unless somebody turns that off. The 137 sentences, the 42 other questions and their answers are tested, **Siri itself was never heard with them** |
| Scanning a product in the coach: everything on the label, warnings, questions about it | Tested, never with a real camera | Tested, never with a real camera |
| What goes together, such as sleep and energy, and a page about the week that can be shared with friends | Tested | Tested |
| A product that nobody knows goes to the admins, who approve it for everybody | Tested against a local server. The real one has `0007_products.sql` since 23 December 2026 | Same core, own screens tested with a stand-in server |
| Language model of the phone for questions that the coach does not know | Not built | Everything around it tested, **its answers never checked** |
| Reading Health Connect and Apple Health | Conversion tested, never with a real watch | Conversion tested, never with a real watch |
| Reading new health data by itself: when the app opens, every ten minutes while it is open, and now and then while it is closed | Tested, but how often a phone lets it while the app is closed was never seen | The same |
| Own trainings between the activities, once, also when a watch recorded them too | Tested | Tested |
| Word of a new version on *Today* and in *Settings*, with a link, and once what is new | Tested | Tested |
| After the app stopped, or when a page breaks: the rest goes on, and one tap tells the maker | Tested | Tested |
| Reminders, widgets, app lock | Tested | Tested |
| A widget with today: the training, open challenges or rest, for the lock screen too | Tested, never seen on a lock screen | What it shows is tested. The widget itself was never seen on a lock screen |
| A widget that opens the scanner of the coach, for the lock screen too | Tested, the button in the quick settings never on a real phone | The opening of the scanner is tested. The widget itself was never seen on a lock screen |
| Counting repetitions with the camera | Tested with simulated movement and a real photo. The counting itself was measured on real videos, see [AI_MODELS](docs/AI_MODELS.md) | Tested with simulated movement; the same counting. Finding a body in a photo does not run in the simulator, so **that part is untested** |
| Encrypted backup, automatic backup, export, erase | Tested | Tested |
| Account, encrypted sync, devices | Tested against a local server, not yet with people on the real one | Same core and own screens, not yet with people on the real one |
| A code by e-mail on a new phone | Tested against a local server with real e-mails. The real one has the file for it since 23 December 2026, but no e-mail from it has been seen yet | Same core, own screen tested with a stand-in server |
| Friends with a code or a QR code of five minutes, groups, posts with photos and videos, comments, news | Tested against a local server, not yet with people on the real one | Same core and own screens, not yet with people on the real one |
| Challenges by the day, week or month, up to a year and with a goal that goes up, also in seconds, with proof, confirmation, breaks, teams, rounds, reminders and encouragement | Tested against a local server, not yet with people on the real one | Same core and own screens, not yet with people on the real one |
| Blocking, reporting, objections, moderation, feedback | Tested against a local server, not yet with people on the real one | Same core and own screens, not yet with people on the real one |
| Developer pages for admins: reports, feedback, people, letting somebody in, new products, numbers, and one notification for everything that waits | Tested against a local server, not yet on the real one | Same core and own screens, not yet on the real one |
| Deleting an account with a code by e-mail | Tested against a local server with real e-mails | Same core, own screen tested with a stand-in server |
| Dutch, English, French, German; light, dark, large text, tablet | Tested | Tested |

Accounts, sync and friends need a server. The owner made a Supabase project on 22 December 2026, and the builds use it since then. Every build checks from outside that the database is complete, closed to strangers and that signing in is on. The owner signed in on it with Google the same day. Sync between two phones, friends and photos **have not been tried on it yet**. Without the address of a server the apps hide these screens: [DEPLOYMENT](docs/DEPLOYMENT.md).

**Last round, 31 December 2026, versions 0.3.0 (173) and 0.3.1 (183).** Passed for 0.3.1: all 539 tests of the core, the checks of the database, 206 tests of the Android app, and the released Android app on virtual phones with Android 8 and 17.

On virtual iPhones, 0.3.0 passed the 10 tests of the coach, one of them after the test itself was repaired, and the 3 that open every screen on iOS 26.2, and 31 of the 34 about training, food and health on iOS 26.5 (32 on iOS 26.2). Two of the others still looked for old words and pass now, on both versions. 0.3.1 passed the 18 about friends on iOS 26.2.

The last one, about adding food, did not get past the first screen in the time that a test waits: twice on iOS 26.5 and twice on iOS 26.2. On each of the two it also passed twice. The app did open by itself: two seconds after one of those tests gave up, the whole page *Today* was there. Another time iOS itself did not answer yet. It only happened within minutes after the virtual iPhone itself had started, on a Mac with a load of about 500, and in rounds that skip the unit tests, which open the app first. Those rounds now open the app once before the tests, and after that it passed at the first try on both. How long the very first start takes on a real iPhone was not measured.

The row *50 × Burpees* in the history still is not found by the test tool on iOS 26.5 after a look at *Today* and back, as under 0.2.2. A finger opens it.

**Version 0.2.2 (156), 28 December 2026.** Passed: all 502 tests of the core, the checks of the database, 180 tests of the Android app, and the released Android app on virtual phones with Android 8 and 17. On virtual iPhones with iOS 26.5 and 26.2 the tests without a screen passed, and on iOS 26.2 the 18 of friends.

The two new tests through the screen, about adding what you did and about the card of the week, passed on iOS 26.2. On iOS 26.5 the first one failed once: the test tool said that nobody can reach a row in the history, although it stands there. A tap on that place opens it. Another run showed more: right after adding, the tool finds the row, and only after a look at *Today* and back it does not. The rows around it stay reachable, and so does this one for a finger. The test now taps on the place of the row then, and says so in its log. Whether VoiceOver is bothered by it when somebody feels around on the screen was not tried.

The 10 tests of the coach passed on both versions, and the 3 that open every screen on iOS 26.5.

The 31 tests of training, food and health all passed at the first try on iOS 26.2. On iOS 26.5 29 of 31 did. The two others, and what came out when they ran again:

- *A milestone*. The tap on *Save* did nothing, on a virtual iPhone that had stood still for half a minute. After that it passed three times out of three, on both versions.
- *An activity with its map*. The test swiped back to the top of a long page, but stopped halfway and tapped on a map behind the bar. Now it goes on until the map is really there. Run again, it passed the first time on both versions and failed the second time on both, each time because of the test: on iOS 26.2 the map was still on from the time before, and on iOS 26.5 a tap on the bar at the bottom got lost, so the test went looking on the wrong page. Now each test starts without the map, and looks whether the bar shows the part that it chose. After that it passed three times out of three, on both versions.

No fault in the app came out of this. A tap that gets lost now stands in the log, so it is noticed when that happens more often.

**Version 0.2.1 (140), 27 December 2026.** Passed: 489 tests of the core, of which 25 need a server and got a local one, the checks of the database, 174 tests of the Android app, and the released Android app on virtual phones with Android 8 and 17. On a virtual iPhone with iOS 26.5 all 29 tests of training, food and health passed at the first try, and so did the 47 without a screen. One more needs a real camera and is skipped.

The tests of friends, of the coach and the ones that open every screen were still running when the version was given out. They finished afterwards, on the same code of the app:

- Friends, 18 tests, and the coach, 10 tests: all passed at the first try on iOS 26.5.
- Every screen in light and dark, and the main screens in German with large text, 3 tests: all passed on iOS 26.2. Before that they failed there once, because the virtual iPhone lost a tap and the test went on as if the page had opened. The test now looks whether a page opened. One more round failed on a Mac that was stuck, and its report was lost, so that reason is not known.

The round before this version found a real fault: whoever took more than half a minute on the page where Apple asks for permission read under it that Apple Health did not answer. Time on that page no longer counts.

**Version 0.2.0 (126), 26 December 2026.** Passed: 479 tests of the core, of which 25 need a server and got a local one, the checks of the database, and 170 tests of the Android app. The released Android app also passed 14 of 14 on virtual phones with Android 8 and 17. On a virtual iPhone with iOS 26.5 the 28 tests of friends and the coach passed at the first try, and so did the 3 that open every screen and the 46 without a screen. One more needs a real camera and is skipped.

The 28 of training, food and health did not all pass at once. On iOS 26.5 two failed:

- *A record in kilograms*, twice. The drawings on the page under it kept on moving at full speed, which costs battery for nothing and probably was too much for the slow virtual iPhone. What somebody filled in was never wrong. In the code such a drawing now stands still. That is not in 0.2.0 yet.
- *A page that breaks*. The virtual iPhone lost the end of a tap. After that it passed three times out of three.

On iOS 26.2 seven failed, all for one reason: iOS itself says something the first time that an app starts a workout, and the tap on its *OK* got lost. The words stayed over the buttons at the top of the tests that came after it.

**After 0.2.0**, with the drawings that stand still, only the tests of training, food and health ran again, not those of friends and the coach:

- iOS 26.2: all 28 passed.
- iOS 26.5: 27 of 28. The one about Apple Health did not get past the page on which Apple asks for permission, because a tap got lost. Now the test looks whether everything is on, and it passed two times out of two. Repeated on iOS 26.2, where it had passed before, it then failed once: a tap in the middle of the field for repetitions did nothing.
- The record in kilograms failed once more on iOS 26.5, when the virtual iPhone stood still for a minute. After that it passed three times out of three, and also in both rounds of 28.

Counted over all these rounds, the test about Apple Health is the weak one on iOS 26.2: it passed two times and failed four. On iOS 26.5 it passed six times out of eight. A look at what the virtual iPhone was doing shows why it is so slow then: its own Apple Health makes up data at full speed, and even goes on after the app is closed. No real iPhone does that. In the last failure no new heart rate came in around the lost tap, and the app itself kept answering. So nothing points at the app, but the workout that runs along was not tried on a real iPhone with a heart rate strap. In that part the test now taps again and says so. Until 28 December 2026 a filter kept those words out of the log on GitHub, so for the rounds before that nobody can tell how often a tap got lost. In the last round it passed on both versions, and then failed on both when it started again on the same virtual iPhone. The workout that ran along had locked up Apple Health there (see [KNOWN_LIMITATIONS](docs/KNOWN_LIMITATIONS.md)), so that never answered the second time. The app said that the training was not in Apple Health yet, as it should, but the button to read new data kept saying "Loading". From 0.2.1 on it says after a while that Apple Health does not answer. Such a passed test therefore shows that the app deals with a workout that Apple Health does not keep, and the keeping itself is only shown with the workout that is written afterwards.

One version earlier, a workout that was going on once did not open after a tap on a virtual iPhone. The cause was not found, and it was not seen again. On iOS 18.6 the tests of training, food and health passed two versions earlier.

On iOS 17 the app was never tried. The real server has every file up to `0008_routines.sql`.

## For friends

| Part | State |
| --- | --- |
| One page with the newest IPA and APK, how to install them, and a film | [Online](https://seperatebugle21.github.io/cadans/) since 26 December 2026, and looked at there. Both downloads work without an account and are the same files as those of the tested run. |
| A source for AltStore, SideStore, Flare Store, ESign, Feather and Scarlet | Built after how those apps read one, and tested against that. **Never tried in those apps themselves.** |
| Giving out a version | One job on GitHub, started by hand. Used for 0.2.0, 0.2.1, 0.2.2 and 0.3.0. |

## Not built

These were in the original plan and are missing. The apps show no buttons for them.

**Coach and camera**
- A free conversation with the coach. It answers questions one by one from fixed rules, see [AI_MODELS](docs/AI_MODELS.md).
- Recognising exercises and judging technique
- Choosing and downloading models

**Friends**
- Push notifications. The app looks for news in the background instead: at the soonest every 15 minutes, and the phone decides when.
- Challenges with people outside your friends and groups. That is a choice, for safety.

**Accounts and devices**
- Sign in with the sheet of the phone itself. Google, Microsoft and others open the browser.
- Direct connections with Garmin, Oura, WHOOP and Samsung, and watch apps

**Smaller**
- Allergies and diets as a filter in the food search
- Voting on ideas, surveys, and reports about faults that go out without asking
- A system for paid features. Nothing is paid; [ROADMAP](docs/ROADMAP.md) says where it would go.

## Known faults

On an iPhone with iOS 26.2 the muscle map stopped answering when somebody chose a muscle and then quickly scrolled back to the top. The coach page did the same once, earlier. The log shows iOS placing the parts of a page over and over again. Every page of the iPhone app is now built all at once instead of piece by piece, and a long list shows a hundred rows with a button for more.

[KNOWN_LIMITATIONS](docs/KNOWN_LIMITATIONS.md) lists what the apps cannot do or what was not measured.

## Next steps

1. Try what is new on a phone: filling in a training afterwards, the page *Progress*, the muscle map on *Training*, the widget *Today* on the lock screen, the new questions for Siri, a photo of a plate, a plank that counts by itself, the page of an activity with a real route, Siri with the app locked, a photo of a label, a guided session, a routine for a friend and a QR code.
2. Check the trademarks for the name ([BRAND](docs/BRAND.md)), and choose a licence for the code.
3. See whether a code by e-mail arrives from the real server. Then try a new phone, sync, friends and photos with two phones.
4. An Apple Developer account, if the iPhone app has to go in the App Store or needs push notifications.

## Decisions

| Decision | Why |
| --- | --- |
| One core in Kotlin, two native interfaces | The rules are written and tested once; each app still feels at home on its phone |
| Data on the phone first, server optional | Works without internet and account, costs nothing |
| Synced data encrypted on the phone, with a copy of the key on the server | People lose a recovery code, so a code by e-mail is enough on a new phone. The price: whoever runs the server could open the data. A switch turns that off. Chosen by the owner on 23 December 2026. |
| Coach with fixed rules | Can be explained and checked, works offline, never invents |
| No calorie or weight targets under 18, no account under 13 | Safety |
| Friends only through a code, no search and no chat | Safety, above all for young people |
| The name is *Cadans* | Chosen by the owner on 22 December 2026 |
