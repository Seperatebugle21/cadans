# Architecture

```mermaid
flowchart TD
    subgraph phone[On the phone]
        ios[iOS app<br/>SwiftUI, widgets, live activity]
        android[Android app<br/>Compose, widgets, workout notification]
        core[Shared core in Kotlin<br/>rules, storage, texts, sync]
        user[(User data<br/>SQLite)]
        food[(Food and exercises<br/>read-only SQLite)]
    end
    cloud[(Supabase<br/>encrypted items, and what<br/>friends may see)]
    ios --> core
    android --> core
    core --> user
    core --> food
    core <-->|optional| cloud
```

## Parts

| Folder | What it is |
| --- | --- |
| `shared/` | The core. Everything that decides or calculates something, and every text. |
| `androidApp/` | Android interface, Health Connect, widgets (Glance), workout service |
| `iosApp/` | iOS interface, Apple Health, widgets, live activity. `project.yml` describes the Xcode project. |
| `backend/` | Database migrations, access rules, their tests and a local server in Docker |
| `admin/` | The page for moderators: one HTML file without a build or libraries |
| `data/`, `tools/` | Food and exercise data as text, and the scripts that build the databases |
| `i18n/strings.psv` | All interface texts in English, Dutch, French and German |

## Rules that keep it maintainable

1. **The core decides, the apps show.** A screen never calculates a target or a record. If both platforms need it, it goes in `shared/`.
2. **Everything works offline.** Screens only read and write the local database. Sync is a separate process.
3. **Unknown is not zero.** Missing nutrients, sleep stages and measurements stay empty all the way to the screen.
4. **The coach proposes, the user decides.** Only `CoachBook.approve` can carry out a proposal.
5. **Texts only in `strings.psv`.** The build fails when a language is missing or a placeholder differs.

## The core

`AppCore` is the single entrance. It hands out one "book" per subject:

| Book | Responsible for |
| --- | --- |
| `training` | Exercises, routines, workouts, records, plans |
| `nutrition` | Food search, meals, planning, shopping list, recipes, water |
| `health` | Measurements, sleep, check-in, activities, recovery |
| `milestones` | Goals with a number and a day, and how far along they are |
| `profiles` | Profile, targets, permissions, arrangement of the first screen |
| `coach` | Insights, proposals, notes |
| `talk`, `menus` | Questions with their answers, also as a text to read aloud, and the menu for a week |
| `sessions` | Guided sessions |
| `recipeLinks` | A recipe from a page on the internet or from pasted text |
| `reports` | Figures over a month, quarter or year, and the spreadsheet |
| `social` | Friends, groups, posts, news, challenges, reports and feedback. Keeps the last known state for when there is no connection. |
| `updates` | Whether there is a newer version on GitHub, and what is new after an update |
| `troubles` | What went wrong the last time, without anything personal, and sending it |
| `reminders`, `trash`, `backup`, `account` | What their names say; `account` and `social` only exist when a server is configured |

`movements` puts the trainings of the app and the activities of a watch in one list. A training that the watch recorded too stands there once.

Calculations are pure functions without storage (`Recovery`, `Targets`, `Progression`, `PlanGenerator`, `Coach`, `Standings`), which makes them easy to test.

## Data flow

Every change goes to `RecordStore`, which raises a counter. A visible screen follows that counter and reads again on a background thread. There is no second copy of the data in memory to keep up to date.

## When something goes wrong

- **A page that breaks** shows a short message with a button to try again and one to report it, and the rest of the app goes on. Pages read their data through one place in each app that catches the error (`ui/Broken.kt`, `Design/Broken.swift`). On iOS every function of the core that a page reads is marked with `@Throws`, because an error that crosses from Kotlin into Swift without it ends the app.
- **An app that stops** leaves a small file behind (`platform/Stops.kt`, `Core/Stops.swift`). At the next start *Today* asks whether the maker may know. A fault while drawing a page still ends the app: neither system lets an app catch that.
- Reports go through the same door as *Send feedback*, so the server needed nothing new.

## iOS and Kotlin

Kotlin reaches Swift through an Objective-C framework, `CadansCore`. `shared/src/iosMain/.../SwiftNames.kt` and `iosApp/App/Core/Bridge.swift` hold the few additions that make it pleasant to use. Widgets do not contain the core: the app writes a small file with ready-made texts for them.

## Decisions

| Decision | Alternative | Why |
| --- | --- | --- |
| Documents in one table | A table per type | Sync, trash, history, backup and export work for every type without extra code |
| Last change wins, the loser is kept | Asking the user, or merging fields | Conflicts are rare for one person with a few devices, and nothing is lost |
| Data encrypted on the phone, and a copy of the key on the server | Only a recovery code | Health data should not stand readable in tables, but people lose a recovery code. A code by e-mail opens the data on a new phone. The price: whoever runs the server could open it. Who does not want that turns it off. |
| Friends in separate, readable tables | Encrypting for each friend | Moderators have to be able to act, and people under 18 need protection. Kept small instead: names, minutes and totals, and what somebody chooses to post. |
| Bundled food database | Online search | Works offline, no rate limits, no one sees what you look up. The price: 107,590 products, updated with the app. |
| Metric units only | Also pounds and miles | The first audience is Belgium and its neighbours |
| No dependency injection framework | Koin, Hilt | One object with a handful of parts does not need one |
