# Roadmap

Order: first make what exists trustworthy on real phones, then add.

## Next

1. **Trying it on real phones**: Health Connect and Apple Health with a watch, scanning, reminders, a long workout with the screen off.
2. **Going live with accounts**: a Supabase project, own e-mail provider, privacy statement.
3. **Sign in with Apple and Google**: the core can do it. It needs the app registered with both companies.

## Later

| Subject | What it needs |
| --- | --- |
| Friends, groups and challenges | Data that others may see, so not end-to-end encrypted like the rest: its own tables, rules and permissions |
| Blocking, reporting and appeals | Must be there before anything social goes live, with extra protection for minors |
| Counting repetitions with the camera | A check of the model's licence, and tests with real people |
| Direct connections with Garmin, Oura, WHOOP and Samsung | An application to each company, see `RESEARCH.md` |
| Watch apps | Separate apps for Apple Watch and Wear OS |
| Conversations with an on-device model | A model that is free, good in Dutch and clearly labelled |
| Feedback in the app with an admin page | A live server |

## Only with the owner's approval

- The final name
- Anything that costs money
- Subscriptions. There are none, and no feature is locked. If this ever changes, the check belongs in one place in `AppCore`.
- Publishing in a store
