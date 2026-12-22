# Privacy

This describes what the app does. It is the basis for a privacy statement, not a replacement for one: have it checked before a public release.

## In short

- The app works without an account. All data then stays on the phone.
- No ads, no trackers, no analytics, no sale of data, no training of AI on personal data.
- Synced data is encrypted on the phone. The server cannot read it. Friends and challenges are the exception, and nobody has to use them.

## What goes where

| Data | Phone | Server (only with an account) |
| --- | --- | --- |
| Profile, training, food, health, notes of the coach | Yes | Encrypted |
| E-mail address, language, device names, time of last use | Yes | Readable |
| Password | No | As a hash, by the sign-in service |
| Name and address of the profile picture, when you sign in with Google, Microsoft or another company | No | Kept by the sign-in service. The app does not use them. That company sees that you use Cadans, and when you sign in. |
| Automatic backups | Encrypted, in the folder you choose. If that folder belongs to a cloud service, that service gets the encrypted file. | No |
| Friends and challenges: display name, under 18 or not, kind, minutes and day of recent activities, daily totals | Yes | Readable, only after joining. Friends see it, and the other people in a challenge see the totals. |
| Reports, decisions and feedback | No | Readable for moderators |
| Camera image while scanning or counting | Not stored | No |
| Food searches | On the phone only | No |
| Apple Health and Health Connect | Read, never written | Encrypted, when sync is on |

## Permissions

Every permission is asked when it is needed, and the app keeps working without it: camera for scanning and counting, notifications for reminders and the rest timer, health data for importing.

The coach has its own permissions per subject: training, nutrition, sleep, recovery, body, remembering and speaking up by itself. All of them are off until the user turns them on. What the coach remembers can be read, changed and erased.

## Friends and challenges

- Off until somebody joins, and what friends see is a separate switch that starts off.
- There is no search and no public profile. Friends are only made with a one-time code.
- Never shared: weight, food, sleep, health values, exercises, routes, or the reason for an excused week.
- Activities disappear for friends after 14 days.
- Leaving or deleting the account removes the name, the friendships and the results. A report about somebody stays until a moderator closes it, without a link to the deleted account.

## Your rights in the app

| Right (GDPR) | Where |
| --- | --- |
| Access and portability | Settings, Backup, Export: readable JSON |
| Correction | Everything can be edited |
| Erasure | Delete an item (30 days in the trash), erase the device, or delete the account with all server data |
| Withdraw consent | Coach permissions, sign out, or the permissions of the system |

## Minors

- Under 13 the app cannot be used.
- Under 18 there are no calorie or weight-loss targets, and the related questions are not asked.
- With friends: people in a challenge who are not friends with somebody under 18 do not see their name. Challenges have lower limits, and races for the most are not possible with them. Reports about them come first.
- An account needs the age at which someone may agree alone: 13 in Belgium, 15 in France, 16 elsewhere.

The age is what the user fills in; it is not verified.

## Before going live

Decide how long closed reports and feedback are kept: nothing removes them automatically yet. The owner also has to: name the responsible person or company, pick the server region (an EU one), sign the data processing agreement with Supabase, publish a privacy statement, and assess the risks of processing health data (a DPIA).
