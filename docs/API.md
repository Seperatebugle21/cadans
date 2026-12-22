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
| Sign in with an Apple or Google token | `POST /auth/v1/token?grant_type=id_token`. The core supports it, but there is **no button for it yet**. |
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

## Limits

| Limit | Value |
| --- | --- |
| One item | 256 KB |
| One account | 20 MB (error `CDN01`) |
| Devices | The 20 most recently used |

Sending the same version twice does nothing, so a request can always be repeated after a lost connection.
