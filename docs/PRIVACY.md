# Privacy

This describes what the app does. It is the basis for a privacy statement, not a replacement for one: have it checked before a public release.

## In short

- The app works without an account. All data then stays on the phone.
- No ads, no trackers, no analytics, no sale of data, no training of AI on personal data.
- Synced data is encrypted on the phone. The server cannot read it.

## What goes where

| Data | Phone | Server (only with an account) |
| --- | --- | --- |
| Profile, training, food, health, notes of the coach | Yes | Encrypted |
| E-mail address, language, device names, time of last use | Yes | Readable |
| Password | No | As a hash, by the sign-in service |
| Camera image while scanning or counting | Not stored | No |
| Food searches | On the phone only | No |
| Apple Health and Health Connect | Read, never written | Encrypted, when sync is on |

## Permissions

Every permission is asked when it is needed, and the app keeps working without it: camera for scanning and counting, notifications for reminders and the rest timer, health data for importing.

The coach has its own permissions per subject: training, nutrition, sleep, recovery, body, remembering and speaking up by itself. All of them are off until the user turns them on. What the coach remembers can be read, changed and erased.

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
- An account needs the age at which someone may agree alone: 13 in Belgium, 15 in France, 16 elsewhere.

The age is what the user fills in; it is not verified.

## Before going live

The owner has to: name the responsible person or company, pick the server region (an EU one), sign the data processing agreement with Supabase, publish a privacy statement, and assess the risks of processing health data (a DPIA).
