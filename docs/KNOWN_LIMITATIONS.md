# Known limitations

## Both apps

- **Hardly used on a real phone.** The owner has the iPhone app on a phone; the Android app was never on one. Almost everything was only tested in simulators and automated tests.
- **Accounts, sync, friends and challenges were only tested against a local server.** The builds use a real one since 22 December 2026. Signing in with Google works there; sync, friends and photos still have to be tried.
- Signing up and a new phone need a code from an e-mail. Supabase itself only writes to members of the project's team, and then with a link instead of a code. So this works **after a mail service is connected** (`DEPLOYMENT.md`). Until then people can sign in with Google, and use their recovery code on a new phone.
- With a code by e-mail, whoever runs the server could open the synced data. *Account* has a switch against that (`SECURITY.md`).
- **Metric units only.**
- **The coach is not a chatbot.** It knows about 45 subjects and recognises them by words, so an unusual sentence can be misunderstood. It does not remember the question before. No doctor or dietitian has read its texts.
- A calorie goal can go below the advice, but not below 1,200 kcal (or resting energy, if that is less), and not under 18, during pregnancy or breastfeeding, or when underweight. More than 10,000 kcal is refused as a typing mistake.
- With years of health data, the first sync takes a while and uses about 9 of the 20 MB of an account after ten years (an estimate).
- Signing in with Google, Microsoft and others opens the browser instead of the sheet of the phone itself, and needs the app registered with each company. It works with Google on the real server. The others were only tested against a stand-in.
- The food database is a snapshot from 21 December 2026 and is updated together with the app. It knows 1.5 million barcodes, but not everything in every shop. Of 45,784 only the name is known.
- A product that nobody registered has to be entered by somebody and looked at by an admin before others see it. A wrong value that the admin does not notice then reaches everybody, until an admin removes the product.
- Numbers that a shop makes itself, such as for weighed cheese (they start with 2), mean something else in every shop, so they are not shared.
- The larger list makes the app about 35 MB bigger on the phone.
- A product that was entered wrongly in Open Food Facts can look believable. See `DATA_SOURCES.md`.
- A scanned product only shows what volunteers filled in. The texts and the fixed warning say so, but the app cannot know what is missing. **Never rely on it with an allergy.** The coach leaves out allergens from its own meal ideas, not from foods you ate before with an unclear name.
- Ingredients stand in the language somebody typed them in. A question such as "is there pork in it" can then miss a word, and the answer says so.
- A friend with an older version of the app sees a challenge in seconds as repetitions, with the same numbers.
- Trainings are written to Apple Health, not to Health Connect.
- Most of the 2569 exercises have an English name in every language, as in most gyms. The common ones are translated, and search knows the muscles in every language.
- The moving drawings of the exercises are simple figures of our own. They show the movement, not every detail of the technique, and no trainer has looked at them. An exercise of your own has none.
- Automatic backups are made while the app is open, not at night. On Android the folder has to come from an app that offers folders; Google Drive does not.
- Counting with the camera misses about one in seven push-ups and squats in videos of real people, and more with other exercises (`AI_MODELS.md`). It rarely counts too many. In a plank seen from the front it cannot see knees that touch the floor.
- What goes together is a comparison, not a proof. Something else can be behind both.
- The French and German texts have not been read by a native speaker.
- The age is not verified.
- What a watch measured at night is read for the last 30 days, and every ten minutes of heart rate becomes one average. "As usual" compares with your own last four weeks and starts after seven nights. It is no medical judgement, and no doctor has looked at it. **It was never tried with a real watch.**
- Friends and challenges only know what the phone sends. Somebody with a modified app can invent results.
- There is no chat, on purpose.
- News from friends is not pushed. While the app is open it looks every 45 seconds. When it is closed the phone decides: every 15 minutes at the soonest, often later. So an encouragement or a challenge that a friend finished can come late. Real push notifications need a paid Apple account and a service that sends them.
- Videos are at most 30 seconds. Photos and videos have not been sent to a hosted server yet, only to a local one.
- Photos and videos are not possible under 18.
- Proof in a challenge can be faked. Only the other people in it can judge it.
- The free Supabase plan has 1 GB for files. With many videos that fills up.
- Somebody has to look at the reports. The notification for admins comes from the phone of the admin itself, so with the same delay as other news. The page in the browser is only in English.
- That notification also tells about a server that gives errors for ten minutes, that misses a file or that is nearly full. A server that cannot be reached at all looks the same as a phone without internet, so the app says nothing about that.
- Who gets no code by e-mail can still delete the account, but has to wait three days.
- An admin sees nothing of what somebody stored. For who turned the code by e-mail off and lost the recovery code, letting in starts the storage on the server anew.
- The app lock hides the screens, not the widgets and notifications, and it pauses during a workout.

## iPhone

- The package from GitHub is **not signed** and cannot be installed as it is.
- The widget that opens the scanner needs nothing from the app, so it works with every signature. On a locked phone, iOS first asks for your face or code. That cannot be skipped.
- The other widgets need something that they share with the app: an app group, or a part of the keychain. A signing tool can leave both out. The second way was built after the widgets stayed empty on a real iPhone, and **has not been seen working there yet**. With a free Apple ID Apple Health may not work either, because Apple limits those rights.
- An iPhone has no heart rate sensor. A workout in Apple Health only gets measured energy with a strap or earphones that measure it. Otherwise it holds the estimate of the app. There is no app for the watch.
- From iOS 26 the workout in Apple Health runs along with the training. Before that it is written when the training is over. When the phone is locked at that moment, Apple Health cannot be reached. The app then says so and tries again when you come back to it. Shorter than a minute is not kept, and at most three hours.
- Bringing a deleted training back from the trash does not put it back in Apple Health.
- The virtual iPhone (iOS 26.2) makes up a heart rate during a workout, and Apple Health can lock itself up while doing so (`HDFakeDataCollector` and `HDWorkoutManager` wait for each other). It happens with about half of the workouts there, so the test accepts it for a workout that runs along, and checks the keeping itself with one that is written afterwards. A real iPhone does not make up a heart rate. The app stops waiting after some seconds, says that the training is not in Apple Health yet and tries again later.
- Reminders are planned 12 days ahead, because iOS keeps at most 64. If you do not open the app for longer, they stop.
- The language model of the phone is used for questions that the coach does not know (iOS 26 with Apple Intelligence). **What it answers was never checked**, because the virtual iPhones do not have it.
- Reading the whole history was never tried with years of real data from a watch. Heart rate variability older than three months becomes one average a day.
- Apple Health does not tell an app that reading was refused. The app can then only say that it found nothing.
- News from friends only shows as a notification when iOS lets the app look for it. That happens less with a low battery, and not at all after somebody swipes the app away.
- Heart rate variability is SDNN here and RMSSD on Android. The numbers cannot be compared.
- The temperature of a night needs a watch that measures it, such as an Apple Watch Series 8 or newer that is worn while sleeping.

## Android

- Without your own key every build is signed differently, so an update needs a removal first. Make a backup before that.
- While the camera counts, the points on the body wander a little from picture to picture: up to 8% of the picture in a test with one photo. Google's own version does the same.
- Health Connect only gives data from before the last 30 days after a separate permission, and older versions of it not at all. Only the 200 newest activities get their distance and energy.
- Not every watch gives its phases of sleep, breathing, oxygen or temperature to Health Connect. The page about a night shows what is there.
- Some manufacturers stop apps in the background, which can delay reminders.

## Not built

Recognising exercises or food with the camera, watch apps, and direct connections with watch brands. The apps do not show buttons for them. See `ROADMAP.md`.
