# Project status

Last updated on 22 December 2026, version 0.1.0.

**Phase:** a first version of both apps. Everything below under *Works* is built, connected to storage and covered by automatic tests. **Nobody has used it on a real phone yet**, and that is the most important next step.

## Works

"Tested" means that an automatic test runs it on every push. How is in [TESTING](docs/TESTING.md).

| Part | Android | iPhone |
| --- | --- | --- |
| Introduction with questions that depend on age and goals | Tested | Tested |
| Home screen that arranges itself, or as you like it | Tested | Tested |
| Training: exercises, plan, routines, workout, rest timer, records, progress | Tested | Tested |
| Food: search, barcode, recipes, saved meals, meals that fit the day, planning, shopping list, nutrients | Tested | Tested |
| Sleep, measurements, check-in, recovery, activities, reports | Tested | Tested |
| Milestones: a weight, a lift or a distance to reach, with or without a day | Tested | Tested |
| Coach with fixed rules, permissions, memory and proposals | Tested | Tested |
| Reading Health Connect and Apple Health | Conversion tested, never with a real watch | Conversion tested, never with a real watch |
| Reminders, widgets, app lock | Tested | Tested |
| Counting repetitions with the camera | Tested with simulated movement and a real photo | Tested with simulated movement. Finding a body in a photo does not run in the simulator, so **that part is untested** |
| Encrypted backup, automatic backup, export, erase | Tested | Tested |
| Account, encrypted sync, devices | Tested against a local server, **off in the builds** | Same core, **off in the builds** |
| Friends, challenges, blocking, reporting, feedback | Tested against a local server, **off in the builds** | Same core, **off in the builds** |
| Dutch, English, French, German; light, dark, large text, tablet | Tested | Tested |

Accounts, sync and friends need a server. The code for it is ready, but the owner has to create a free Supabase project first: [DEPLOYMENT](docs/DEPLOYMENT.md). Until then the apps hide those screens.

## Not built

These were in the original plan and are missing. The apps show no buttons for them.

**Coach and camera**
- Asking the coach a question in your own words, and new dishes you never ate. That needs a language model. No free one that runs on a phone was good and honest enough, see [AI_MODELS](docs/AI_MODELS.md).
- Recognising exercises, judging technique, and recognising food with the camera
- Choosing and downloading models

**Friends**
- Posts, photos, videos, comments, and groups apart from challenges
- Proof with a photo or video, confirmation by a friend, teams, and challenges that repeat
- Push notifications for news from friends

**Accounts and devices**
- Sign in with the sheet of the phone itself. Google, Microsoft and others open the browser.
- Direct connections with Garmin, Oura, WHOOP and Samsung, and watch apps

**Smaller**
- Allergies and diets as a filter in the food search
- Pictures of exercises. There are 917 exercises, not thousands.
- Voting on ideas, surveys and automatic crash reports
- A system for paid features. Nothing is paid; [ROADMAP](docs/ROADMAP.md) says where it would go.

## Known faults

None that a test reproduces. [KNOWN_LIMITATIONS](docs/KNOWN_LIMITATIONS.md) lists what the apps cannot do or what was not measured.

## Next steps

1. Install the Android app on a phone and use it for a week: a workout, food, a night of sleep, reminders.
2. Check the trademarks for the name ([BRAND](docs/BRAND.md)), and choose a licence for the code.
3. Create the Supabase project and turn on accounts.
4. An Apple Developer account, if the iPhone app has to go on real phones with widgets and Apple Health.

## Decisions

| Decision | Why |
| --- | --- |
| One core in Kotlin, two native interfaces | The rules are written and tested once; each app still feels at home on its phone |
| Data on the phone first, server optional | Works without internet and account, costs nothing |
| Synced data encrypted on the phone | The server cannot read health data. The price: without password and recovery code it is gone. |
| Coach with fixed rules | Can be explained and checked, works offline, never invents |
| No calorie or weight targets under 18, no account under 13 | Safety |
| Friends only through a code, no search and no chat | Safety, above all for young people |
| The name is *Cadans* | Chosen by the owner on 22 December 2026 |
