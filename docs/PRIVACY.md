# Privacy

This describes what the app does. It is the basis for a privacy statement, not a replacement for one: have it checked before a public release.

## In short

- The app works without an account. All data then stays on the phone, except the barcode of a product you let the app look up.
- No ads, no trackers, no analytics, no sale of data, no training of AI on personal data.
- Synced data is encrypted on the phone. The app and the developer pages show it to nobody else. The server also keeps the key, so that a code by e-mail opens your data on a new phone: whoever runs the server could technically read it. You can turn that off, and then the server cannot. Friends, groups, posts and challenges are readable for the server, and nobody has to use them.

## What goes where

| Data | Phone | Server (only with an account) |
| --- | --- | --- |
| Profile, training, food, health, notes of the coach | Yes | Encrypted |
| E-mail address, language, device names, time of last use | Yes | Readable |
| Password | No | As a hash, by the sign-in service |
| The key to the synced data, and the recovery code | Yes | Locked, only while *Code by e-mail on a new device* is on |
| Name and address of the profile picture, when you sign in with Google, Microsoft or another company | No | Kept by the sign-in service. The app does not use them. That company sees that you use Cadans, and when you sign in. |
| Automatic backups | Encrypted, in the folder you choose. If that folder belongs to a cloud service, that service gets the encrypted file. | No |
| Friends and challenges: display name, under 18 or not, kind, minutes and day of recent activities, daily totals | Yes | Readable, only after joining. Friends see it, and the other people in a challenge see the totals. |
| Posts, comments, reactions, photos, videos, and notes and proof in a challenge | The last posts | Readable. Friends see a post, or only the group or challenge it was made for. |
| The reason for a break in a challenge | Yes | Readable. Only the person who may approve it sees it, which is the one who made the challenge. |
| Reports, decisions and feedback, with your e-mail address when you ask for an answer | No | Readable for admins |
| E-mail address, name in friends, dates, number of devices, how often reported, size of the encrypted data | Yes | Readable for admins. They cannot open the encrypted data. |
| The route and heart rate of an activity | Read from Apple Health or Health Connect when you open that activity, and not kept | No |
| The map under a route | Android: the squares of the map stay on the phone for a month | Only after you chose *Show the map*: Apple (iPhone) or OpenStreetMap (Android) then sees your internet address and which area you look at, not the route |
| Camera image while scanning or counting | Not stored | No |
| A photo of a label | Read on the phone, then gone | No |
| A photo of a plate | Looked at on the phone, then gone. Only the foods and grams that you keep go into your diary. | No |
| The page of a recipe that you paste | The ingredients, when you save it | No. The app opens that page like a browser does, so that site sees the internet address of the phone. |
| A routine that you send to a friend | Yes | Readable, until your friend took it or said no, and 60 days at most. Name, exercises, sets and rest, never your weights. |
| A question through Siri | The answer is made on the phone and not kept | No. Apple handles what you say to Siri, see its own privacy statement. |
| Photos in your library | The app only gets the one you pick | No |
| Food searches | On the phone only | No |
| A scanned product, after you allow looking it up | The last 20 products | No. The barcode and the language of the app go to Open Food Facts, an outside database, which also sees the internet address of the phone like any website. Nothing about you goes with it. |
| A product that you add and share | Yes | Name, brand, barcode and the values on the label: readable for everybody once an admin approved it. The admin sees that somebody sent it, not who. Never what you ate or how much. Sharing is a switch on that page. |
| The list of shared products | Yes | The app gets the whole list, so the server never learns which product you scanned |
| What you do not eat | Yes | Encrypted, when sync is on |
| Apple Health and Health Connect, back to the first day if you allow it. For the last 30 nights also what a watch measured: heart rate, variability, breathing, oxygen and temperature | Read. Only on an iPhone, and only when you leave that on, your trainings are written to Apple Health with their time and energy. | Encrypted, when sync is on. The heart rate and energy of a training belong to it. |
| Questions to the coach and its answers | Only while the app runs | No |
| A fault: which error, where in the code, which page, the kind of phone, the versions of the app and the system | The last one, until you send it or say no | Only after you tap *Report a fault*. Admins read it, without your address. Only the name of the error goes along, never its words, because those could hold something that you typed. *See what is sent* shows all of it. Without an account the app opens the sheet of the phone, and you choose who gets it. |
| Whether there is a new version | The answer of the last time | No. At most twice a day the app reads one public file on GitHub, which sees the internet address of the phone like any website. Nothing about you or the app goes with it. *Settings, New versions* turns it off. |

## Permissions

New health data is read when you open the app, every ten minutes while it is open, and now and then while it is closed. On Android that last one needs a permission of its own, on the page *Health data*. What is read this way stays where the table says, no matter whether the app is open.

Every permission is asked when it is needed, and the app keeps working without it: camera for scanning and counting, notifications for reminders and the rest timer, health data for importing.

The coach has its own permissions per subject: training, nutrition, sleep, recovery, body, remembering and speaking up by itself. All of them are off until the user turns them on. What the coach remembers can be read, changed and erased. On an iPhone with Apple Intelligence, a question that the fixed rules do not know goes to the language model of the phone itself, together with the analysis on that page. It does not leave the phone.

Looking up products on the internet is off until you choose it, on the page of a scanned product or with *What the coach may see*. Without it the app shows what it knows by itself.

## Friends and challenges

- Off until somebody joins, and what friends see is a separate switch that starts off.
- There is no search and no public profile. Friends are only made with a one-time code.
- Never shared by itself: weight, food, sleep, health values, exercises and routes. A post can show a workout, record or milestone, and then the app says that friends see the numbers.
- Your week can become a post too. You choose what goes in: training, challenges, sleep, and the number of days on which you logged food. The last two start switched off. Your weight and what or how much you eat are never in it.
- An encouragement in a challenge is one of a few fixed sentences, at most once a day for each person in a challenge. Whoever hides or blocks you gets none.
- A photo or video is made again before it leaves the phone, without the place, the time and the kind of phone. What can be seen in it stays visible, of course.
- Posts stay until somebody removes them. Activities disappear for friends after 14 days, and news after 60 days.
- Leaving or deleting the account removes the name, the friendships, the results, the posts and the files. A report about somebody stays until a moderator closes it, without a link to the deleted account.

## The page for friends and the downloads

The page with the downloads has no cookies, no counters and nothing from other sites. GitHub serves it, so GitHub sees the internet address of who opens it or downloads the app. Tools such as AltStore read the source from GitHub too.

## Your rights in the app

| Right (GDPR) | Where |
| --- | --- |
| Access and portability | Settings, Backup, Export: readable JSON |
| Correction | Everything can be edited |
| Erasure | Delete an item (30 days in the trash), erase the device, or delete the account with all server data, with a code from an e-mail so that nobody else can do it |
| Withdraw consent | Coach permissions, sign out, or the permissions of the system |

## Minors

- Under 13 the app cannot be used.
- Under 18 there are no calorie or weight-loss targets, and the related questions are not asked.
- With friends: people in a challenge who are not friends with somebody under 18 do not see their name. Challenges have lower limits, and races for the most are not possible with them. They cannot send photos or videos. Reports about them come first.
- An account needs the age at which someone may agree alone: 13 in Belgium, 15 in France, 16 elsewhere.

The age is what the user fills in; it is not verified.

## Before going live

Decide how long closed reports and feedback are kept: nothing removes them automatically yet. A report about a post keeps a copy of the text. The owner also has to: name the responsible person or company, pick the server region (an EU one), sign the data processing agreement with Supabase, publish a privacy statement, and assess the risks of processing health data (a DPIA).
