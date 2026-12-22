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
| Forgot the password | `POST /auth/v1/recover`, then `POST /auth/v1/verify` with type `recovery`, then `PUT /auth/v1/user` |
| Sign out, here or everywhere | `POST /auth/v1/logout?scope=local` or `global` |

## Data

| Function | Input | Result |
| --- | --- | --- |
| `push_items` | At most 500 items: `key`, `clock`, `body` | Keys that were refused because the server has a newer version |
| `pull_items` | `after_seq`, `max_items` (at most 1000) | Items after that number, in order |
| `register_device` | `device_id`, `device_name`, `device_platform` | Nothing |
| `delete_account` | Nothing | Removes the account and everything stored for it |

Tables that can be read directly: `key_envelope`, `item` and `device`, each limited to the user's own rows. A device can also be removed.

## Friends, challenges and feedback

`shared/src/commonMain/kotlin/app/cadans/app/SocialBook.kt` is the only code that calls these.

| Function | What it does |
| --- | --- |
| `social_state` | Everything the person may see, in one answer |
| `social_join`, `social_update`, `social_leave` | Taking part, the name and what friends see |
| `friend_code`, `friend_ask`, `friend_answer` | A one-time code, asking with it, and accepting, declining or ending a friendship |
| `friend_attempt` | Counts a try with a code, so that guessing codes has a limit |
| `person_block`, `person_mute`, `person_report` | Blocking, hiding and reporting somebody |
| `share_moments`, `cheer` | Recent activities for friends, and "Well done" |
| `challenge_create`, `challenge_answer`, `challenge_scores`, `challenge_excuse` | Challenges |
| `decision_seen`, `decision_appeal` | What somebody can do with a decision about them |
| `send_feedback` | A message to the owner |
| `moderation_state`, `moderate`, `answer_appeal`, `close_feedback` | Only for people in `app.moderator`. `admin/index.html` uses them. |

| Error | Meaning |
| --- | --- |
| `CDN02` | Suspended, so nothing new can be shared or started |
| `CDN03` | Not possible with these people, for instance a race with somebody under 18 |
| `CDN04` | The friend code is wrong or used |
| `CDN05` | The daily limit was reached |
| `CDN06` | The person does not take part |

## Limits

| Limit | Value |
| --- | --- |
| One item | 256 KB |
| One account | 20 MB (error `CDN01`) |
| Devices | The 20 most recently used |

Sending the same version twice does nothing, so a request can always be repeated after a lost connection.
