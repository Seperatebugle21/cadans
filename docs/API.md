# Server API

The apps talk to the standard Supabase interface: `/auth/v1` for signing in and `/rest/v1` for data. `shared/src/commonMain/kotlin/app/cadans/sync/Cloud.kt` is the only code that does this.

Every request carries the public project key (`apikey`). All data requests also need the user's access token.

## Signing in

| Action | Request |
| --- | --- |
| Create an account | `POST /auth/v1/signup`, with the language for the e-mail |
| Confirm the address with the code from the e-mail | `POST /auth/v1/verify`, type `signup` |
| Send that code again | `POST /auth/v1/resend` |
| Sign in | `POST /auth/v1/token?grant_type=password` |
| Renew the session | `POST /auth/v1/token?grant_type=refresh_token` |
| Which other companies somebody can sign in with | `GET /auth/v1/settings` |
| Sign in with Google, Microsoft or another | A browser opens `GET /auth/v1/authorize` and comes back to `cadans://login?code=…`, then `POST /auth/v1/token?grant_type=pkce` |
| Send a code for a new phone, and enter it | `POST /auth/v1/otp`, then `POST /auth/v1/verify` with type `email` |
| Forgot the password | `POST /auth/v1/recover`, then `POST /auth/v1/verify` with type `recovery`, then `PUT /auth/v1/user` |
| Sign out, here or everywhere | `POST /auth/v1/logout?scope=local` or `global` |

## Data

| Function | Input | Result |
| --- | --- | --- |
| `push_items` | At most 500 items: `key`, `clock`, `body` | Keys that were refused because the server has a newer version |
| `pull_items` | `after_seq`, `max_items` (at most 1000) | Items after that number, in order |
| `register_device` | `device_id`, `device_name`, `device_platform` | Nothing |
| `delete_account` | Nothing | Removes the account and everything stored for it. Only in a session that a code from an e-mail opened in the last 15 minutes, three to fourteen days after `delete_later`, or within an hour after signing up. Otherwise `CDN09`. |
| `delete_later` | Nothing | For who gets no e-mail: from when the account can be deleted without a code |
| `key_keep` | `key`, `code` | Leaves a copy of the key with the server |
| `key_kept`, `key_forget` | Nothing | Whether there is a copy, and removing it |
| `key_open` | Nothing | The copy, only for a session that a code from an e-mail opened in the last 15 minutes, or one time after an admin let somebody in. Otherwise nothing. |

Tables that can be read directly: `key_envelope`, `item` and `device`, each limited to the user's own rows. A device can also be removed.

## Friends, groups, challenges and feedback

`shared/src/commonMain/kotlin/app/cadans/app/SocialBook.kt` is the only code that calls these.

| Function | What it does |
| --- | --- |
| `social_state` | Everything the person may see, in one answer |
| `social_join`, `social_update`, `social_leave` | Taking part, the name and what friends see |
| `friend_code`, `friend_ask`, `friend_answer` | A code that works once, for five minutes (the QR code holds the same as `cadans://friend?code=…`), asking with it, and accepting, declining or ending a friendship |
| `friend_attempt` | Counts a try with a code, so that guessing codes has a limit |
| `routine_send`, `routine_close` | Sends a routine to friends, and takes it away when somebody took it over or said no. The app checks everything in it again before it shows it. |
| `person_block`, `person_mute`, `person_report` | Blocking, hiding and reporting somebody |
| `share_moments`, `cheer` | Recent activities for friends, and "Well done" |
| `group_create`, `group_invite`, `group_answer`, `group_rename`, `group_person` | Groups, and who organises or leaves them |
| `social_feed`, `post_open` | Twenty posts at a time, and one post with its comments |
| `post_create`, `post_delete`, `post_react`, `comment_add`, `comment_delete` | Posts, reactions and comments |
| `content_report` | Reporting a post or comment. A copy of the text goes along, because it can be removed after that. |
| `notices_seen` | Marks news as read |
| `server_level` | Which files the server has run, so that the app only offers what the server knows |
| `challenge_create`, `challenge_invite`, `challenge_answer`, `challenge_remove`, `challenge_stop` | Making a challenge, inviting, joining or leaving, and ending one that repeats |
| `challenge_scores`, `challenge_entry`, `challenge_vote` | Totals that the app measured, what somebody entered with proof, and confirming it |
| `challenge_break`, `break_answer`, `break_cancel` | Breaks |
| `challenge_open` | One challenge with every day of everybody |
| `media_left` | Files of the caller that nothing uses any more |
| `decision_seen`, `decision_appeal` | What somebody can do with a decision about them |
| `challenge_nudge` | One of a few fixed encouragements for somebody in the same challenge, once a day |
| `product_suggest` | A product for everybody. Answers `asked`, `known`, or `added` when an admin sends it. |
| `products_since` | Approved products after a number, 500 at once. **The only function that also works without an account**, because the build uses it too. |
| `send_feedback` | A message to the owner, with the e-mail address of the sender when somebody asks for an answer |
| `moderation_state`, `moderate`, `answer_appeal`, `close_feedback` | Only for people in `app.moderator`. `admin/index.html` uses them. |
| `admin_state`, `admin_people`, `admin_let_in`, `admin_confirm`, `admin_pause`, `admin_resume` | Only for people in `app.moderator`: the developer pages in the app. Reports, objections, feedback and numbers in one answer; people by name or address; and what can be done for one of them. None of them gives back food, training or health, which are encrypted. |
| `admin_products`, `admin_product`, `admin_product_remove` | Only for admins: products that wait, approving (with corrections) or refusing one, and taking one away again |
| `news_mark` | One short text that changes when there is news. The app asks this often and `social_state` only when it changed. |

| Error | Meaning |
| --- | --- |
| `CDN02` | Suspended, so nothing new can be shared or started |
| `CDN03` | Not possible with these people, for instance a race with somebody under 18 |
| `CDN04` | The friend code is wrong or used |
| `CDN05` | The daily limit was reached |
| `CDN06` | The person does not take part |
| `CDN07` | The files have to be removed before the account |
| `CDN08` | Not for somebody under 18, such as sending a photo |
| `CDN09` | Deleting the account needs a code from an e-mail first |

Photos and videos go through `/storage/v1`, bucket `media`: `POST object/media/…` to send, `GET object/authenticated/media/…` to open, and `POST object/sign/media/…` for the address of a video.

## Limits

| Limit | Value |
| --- | --- |
| One item | 256 KB |
| One account | 20 MB (error `CDN01`) |
| Devices | The 20 most recently used |
| One day | 100 friend codes, 50 routines, 40 products, 100 encouragements, 30 posts, 200 comments, 5 groups, 10 challenges, 20 breaks, 10 reports, 30 files, and the same text at most twice |
| Text | 1000 characters in a post, 500 in a comment |
| Files | JPEG or MP4 up to 25 MB, 500 for each person |
| One challenge | 50 people, 4 teams |

Sending the same version twice does nothing, so a request can always be repeated after a lost connection.
