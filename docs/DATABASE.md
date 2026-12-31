# Databases

There are three databases on the phone and one, optional, on a server.

## User data (`user.db`)

Every item a person makes is one document in one table. Sync, backup, trash and history are written once and work for every kind of item.

```sql
record(collection, id, day, payload, clock, deletedAt, dirty)   -- key: collection + id
superseded(collection, id, payload, clock, supersededAt)        -- versions that lost a conflict
setting(name, content)                                          -- this device only
```

| Column | Meaning |
| --- | --- |
| `payload` | The item as JSON |
| `day` | The local calendar day (`2026-12-22`), so a meal stays on its day when you travel |
| `clock` | A hybrid logical clock: time, counter and device. Sorting it as text gives the order of changes. |
| `deletedAt` | Set when the item is in the trash; it is really removed after 30 days |
| `dirty` | 1 until the server has confirmed this version |

Collections: `profile`, `consents`, `nutrition_target`, `home_layout`, `routine`, `routine_skip`, `routine_move`, `exercise`, `workout`, `extra_work`, `feat`, `pin`, `girth`, `food_log`, `food`, `food_wishes`, `recipe`, `saved_meal`, `shopping`, `water_log`, `measurement`, `sleep_night`, `check_in`, `activity`, `coach_memory`, `coach_proposal`.

A routine can have a `schedule`: `from`, and either `weekdays` (1 is Monday) or `everyDays`. What was planned on a day is worked out from that, the finished workouts and the skipped days in `routine_skip` (`routine:day`). Somebody who does a missed training on another day gets an item in `routine_move`: the `day` on which it was planned and the day `to` which it went. It only counts for as long as the routine still falls on that first day. Nothing is stored for a missed day.

Something that was done without a training, such as 50 burpees, is an item in `extra_work`: the `day`, the exercise with its `name` of that moment, an `amount` in repetitions, or in seconds when it is `timed`, and the `kg` if there were any. It is no workout, so it does not count for the plan, the load or the records.

A `workout` that somebody filled in afterwards has `byHand`. When only a name was given, `muscles` holds what somebody pointed at. A record without a weight that somebody wrote down is an item in `feat`, a record that is pinned on top one in `pin`, and a body measurement one in `girth` with its `spot`, the `cm` and the `day`. Charts, records and the muscle map are worked out from these and from the workouts. Nothing is stored twice.

A new field in an item needs a default value, so that older documents can still be read. A field is never renamed or given another meaning.

## Food and exercises (`generic.db`, `off.db`)

Read-only, built by `tools/build_catalog.py` and shipped in the app. Open Food Facts has its own file because of its licence. Next to the products that can be searched it holds 1.4 million barcodes in blocks of 256, compressed with a shared dictionary: one lookup opens one block. A nutrient that is not known is absent, never zero. Searching uses the FTS4 index `food_text`.

## Server

### Synced data (`backend/migrations/0001_sync.sql`)

| Table | Content |
| --- | --- |
| `key_envelope` | The data key, locked with the recovery code. Can be written once and never replaced. |
| `item` | Encrypted items: an unreadable key, the clock and the ciphertext, numbered per user |
| `device` | Name, platform and last use of up to 20 devices |
| `app.account` | Sequence number and storage used, at most 20 MB per user |
| `app.kept_key` (`0006_code.sql`) | A copy of the key and the recovery code for a code by e-mail, locked with the secret `cadans_kept_keys` in Supabase Vault, and until when an admin lets somebody in without a code |

Users can only read their own rows, and writing items goes through `push_items`.

### Products that people add (`0007_products.sql`)

| Table in `app` | Content |
| --- | --- |
| `product` | Approved products: barcode, name, brand, values per 100 g, a portion. A removed one keeps its row, so that phones hear about it. |
| `product_ask` | What still waits for an admin. Who sent it is only kept for the daily limit. |

Phones ask for everything that is new since the last time, 500 at once, and keep it in `user.db` as a food like any other. `tools/fetch_products.py` puts the same list into the next build, so a new phone knows them without internet.

### Friends, groups and challenges (`0002_social.sql` to `0008_routines.sql`)

This data is **not** end-to-end encrypted, because other people see it and moderators have to be able to act. What the app sends by itself is kept small: names, minutes and totals for each day, never food, sleep or health values. Posts, photos and videos hold what somebody chose to share.

| Table in `app` | Content |
| --- | --- |
| `member` | Display name, under 18 or not, sharing on or off, suspended until |
| `invite` | One-time friend codes, only as a hash, for five minutes |
| `routine` | A routine that somebody sent to a friend: its name, exercises, sets and rest, without weights. Gone as soon as the friend took it or said no, and after 60 days at most. |
| `link`, `block`, `mute` | Who is friends with, blocks or hides whom |
| `moment`, `cheer` | Kind, minutes and day of recent activities, and who said "Well done" |
| `circle`, `circle_member` | Groups, who is in them or invited, and who organises them |
| `post`, `reaction`, `comment` | Posts for friends, a group or a challenge, with an optional card, photo or video |
| `notice` | News for one person: an invitation, a reaction, a comment, proof to look at. Gone after 60 days. |
| `challenge`, `participant`, `score` | The rules, whether repetitions are seconds (`timed`), how much the goal goes up and how far, who takes part and in which team, totals for each day, and proof |
| `vote`, `break` | Who confirmed or refused a day, and breaks with their reason |
| `report`, `decision` | Reports, what a moderator decided and why, and the objection |
| `tally`, `moderator`, `feedback` | Daily limits, who may moderate, messages to the owner |
| `call` | An encouragement, or word that a friend finished a challenge that is still open for you |
| `leaving` | Who asked to delete the account without a code from an e-mail, and when |
| `help` | What an admin did for somebody outside a report: let in, address confirmed, suspended or a suspension ended. It stays when the admin leaves. |

Photos and videos are files in the private bucket `media`, named `person/random.jpg`. Somebody can only open one when they may see the post or proof it belongs to. Only the storage service can delete files, so the app removes what nothing uses any more: when a post goes, once a day, and before an account is deleted.

Nobody can read these tables directly. Everything goes through functions that check who is asking (`API.md`).

Row level security is on for every table, also as a second lock on the tables that are closed completely.

## How it was tested

- Speed with four years of data (measured on a build server, not on a phone): one day 4 to 7 ms, a year's trend 131 to 165 ms, the whole history 30 to 65 ms.
- `StoreTest` and `SyncTest` cover conflicts, trash, order of changes and interrupted sync.
- The files in `backend/tests` have 374 checks together, including attempts to read or change another person's rows, to add somebody without a code, and to go over the limits.
