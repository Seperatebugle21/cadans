# Known limitations

## Both apps

- **Only used by a few people.** The owner tried both apps on phones. Almost everything else was only tested in simulators and automated tests.
- **Accounts, sync, friends and challenges were only tested against a local server.** The builds use a real one since 22 December 2026. Signing in with Google works there; sync, friends and photos still have to be tried.
- Signing up and a new phone need a code from an e-mail. Supabase itself only writes to members of the project's team, and then with a link instead of a code. So this works **after a mail service is connected** (`DEPLOYMENT.md`). Until then people can sign in with Google, and use their recovery code on a new phone.
- With a code by e-mail, whoever runs the server could open the synced data. *Account* has a switch against that (`SECURITY.md`).
- **The source was never tried inside AltStore, SideStore, Flare Store, ESign, Feather or Scarlet.** It follows how those apps read a source, as far as their code or explanation is public. For ESign the button to add it was only found in the explanations of other sources, and Flare Store has none, so copy the address there.
- The app says that there is a new version, but cannot install it. Without a store no app may do that.
- A page that breaks no longer ends the app when the fault is in reading its data. A fault while drawing the page still does. Then the app asks at the next start whether the maker may know. When the phone itself ends the app, for instance because its memory is full, there is nothing to report.
- **Metric units only.**
- **The coach is not a chatbot.** It knows about 50 subjects and recognises them by words, so an unusual sentence can be misunderstood. It does not remember the question before. No doctor or dietitian has read its texts.
- A calorie goal can go below the advice, but not below 1,200 kcal (or resting energy, if that is less), and not under 18, during pregnancy or breastfeeding, or when underweight. More than 10,000 kcal is refused as a typing mistake.
- With years of health data, the first sync takes a while and uses about 9 of the 20 MB of an account after ten years (an estimate).
- Signing in with Google, Microsoft and others opens the browser instead of the sheet of the phone itself, and needs the app registered with each company. It works with Google on the real server. The others were only tested against a stand-in.
- The food database is a snapshot from 21 December 2026 and is updated together with the app. It knows 1.5 million barcodes, but not everything in every shop. Of 45,784 only the name is known.
- A product that nobody registered has to be entered by somebody and looked at by an admin before others see it. A wrong value that the admin does not notice then reaches everybody, until an admin removes the product.
- Numbers that a shop makes itself, such as for weighed cheese (they start with 2), mean something else in every shop, so they are not shared.
- **A photo of a label can be read wrongly.** In a test with 947 labels 6% of the values were wrong and 4% were missing (`AI_MODELS.md`). It knows the Latin letters only, and shine, folds and very small print make it worse. The app asks to compare every number with the pack.
- **The kcal of a photo of a plate are an estimate.** On plates that were weighed it was 25 % off on average. On photos from the internet it missed about three in ten foods, most of all small things next to a large dish (`AI_MODELS.md`). It knows 285 foods and cannot see oil, butter, sugar or what lies underneath. It needs to know how big the plate is. It was never tried with people who photograph their own plate. The app always shows the list before it is added.
- **The models for the plate make each app about 100 MB larger.**
- **A recipe from a link** works when the page lists its ingredients in the way that search engines read, or when you paste them. Some sites refuse apps. What a spoon, an onion or "a handful" weighs is an average, so the kcal are an estimate.
- The menu for the week comes from simple rules. It knows no seasons, prices or what is in your fridge.
- The muscle map is an estimate from your sets. It knows nothing about a muscle that is sore from something else. Of a training with only a name it knows no more than the muscles that you point at.
- What the coach says about your progress comes from fixed rules over your own numbers. It cannot see your technique, and with only a few trainings it says that it needs more.
- A training that you fill in afterwards stays in Cadans. It is not written to Apple Health.
- An older version of the app shows a training that was filled in like any other, and does not know pinned records and body measurements.
- The widget *Today* knows a week ahead. Whoever does not open the app for longer sees that the app has to be opened. On Android only some phones and tablets allow widgets on the lock screen; on the others it stands on the home screen.
- Guided sessions are put together by rules, not by a teacher. The names of the exercises are mostly English, also when the voice says them, and a session only runs while the screen is open.
- The code for a friend works for five minutes, and only one at a time: a new one ends the one before it. Some cameras of Android phones do not open the address in the QR code. The scan button in the app always does.
- Another day for a missed training is only looked for in the same week, up to Sunday, and only for routines on fixed days of the week. One that comes every so many days simply waits until it is done. What counts as enough rest is one day between trainings of the same muscles, whatever somebody lifted.
- A routine that you send does not follow later changes, and holds no weights. A friend needs a version of the app that knows it.
- The larger list makes the app about 35 MB bigger on the phone.
- A product that was entered wrongly in Open Food Facts can look believable. See `DATA_SOURCES.md`.
- A scanned product only shows what volunteers filled in. The texts and the fixed warning say so, but the app cannot know what is missing. **Never rely on it with an allergy.** The coach leaves out allergens from its own meal ideas, not from foods you ate before with an unclear name.
- Ingredients stand in the language somebody typed them in. A question such as "is there pork in it" can then miss a word, and the answer says so.
- A friend with an older version of the app sees a challenge in seconds as repetitions, with the same numbers.
- Trainings are written to Apple Health, not to Health Connect.
- Most of the 2569 exercises have an English name in every language, as in most gyms. The common ones are translated, and search knows the muscles in every language.
- The moving drawings of the exercises are simple figures of our own. They show the movement, not every detail of the technique. The short explanations are our own as well, and exercises that are done in the same way share one. No trainer has looked at either. An exercise of your own gets a drawing that fits its muscle, and no explanation.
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

- **Asking through Siri was never heard on a real phone.** The build checks the sentences, not what Siri makes of them. A question that is not in the list only works after "Ask Coach". Siri decides which app gets a question, and sometimes chooses another one or an answer of its own. *Coach* is a second name for the app; if Siri does not take it, *Cadans* works, and so do words of your own in the *Shortcuts* app. A shared iPad or a language that Siri does not offer in a country is not covered.
- An update installs over the app only when it is signed with the same Apple account or certificate and the same app ID. Otherwise iOS refuses it, and the app has to be removed first.
- The package from GitHub is **not signed** and cannot be installed as it is.
- The widget that opens the scanner needs nothing from the app, so it works with every signature. On a locked phone, iOS first asks for your face or code. That cannot be skipped.
- The other widgets need something that they share with the app: an app group, or a part of the keychain. If a signing tool leaves out the first, the app uses the second. If it leaves out both, the widget says so. With a free Apple ID Apple Health may not work either, because Apple limits those rights.
- An iPhone has no heart rate sensor. A workout in Apple Health only gets measured energy with a strap or earphones that measure it. Otherwise it holds the estimate of the app. There is no app for the watch.
- From iOS 26 the workout in Apple Health runs along with the training. Before that it is written when the training is over. When the phone is locked at that moment, Apple Health cannot be reached. The app then says so and tries again when you come back to it. Shorter than a minute is not kept, and at most three hours.
- Bringing a deleted training back from the trash does not put it back in Apple Health.
- The virtual iPhone (iOS 26.2) makes up a heart rate during a workout, and Apple Health can lock itself up while doing so (`HDFakeDataCollector` and `HDWorkoutManager` wait for each other). It happens with about half of the workouts there, so the test accepts it for a workout that runs along, and checks the keeping itself with one that is written afterwards. A real iPhone does not make up a heart rate. The app stops waiting after some seconds, says that the training is not in Apple Health yet and tries again later.
- Reminders are planned 12 days ahead, because iOS keeps at most 64. If you do not open the app for longer, they stop.
- The language model of the phone is used for questions that the coach does not know (iOS 26 with Apple Intelligence). **What it answers was never checked**, because the virtual iPhones do not have it.
- Reading Apple Health while the app is closed happens when iOS allows it, often a few times a day. It is not possible while the phone is locked, and it stops after somebody swipes the app away. Opening the app always reads.
- Reading the whole history was never tried with years of real data from a watch. Heart rate variability older than three months becomes one average a day.
- Apple Health itself can hang, which was only seen on a virtual iPhone. Every question to it gets 20 seconds, or a minute when the whole history is read, and the page that asks for permission gets half a minute to appear. After that the button says that Apple Health did not answer. The app cannot repair it.
- Apple Health does not tell an app that reading was refused. The app can then only say that it found nothing.
- News from friends only shows as a notification when iOS lets the app look for it. That happens less with a low battery, and not at all after somebody swipes the app away.
- Heart rate variability is SDNN here and RMSSD on Android. The numbers cannot be compared.
- The temperature of a night needs a watch that measures it, such as an Apple Watch Series 8 or newer that is worn while sleeping.

## Android

- An APK from before the fixed key was used has to be removed one last time, after a backup. After that every newer one installs over it. A build without the secret `ANDROID_SIGNING_KEY` still needs a removal, and says so (`DEPLOYMENT.md`).
- **There are no own questions for the assistant of Google**, because it only takes those from apps in the Play Store. Holding the icon of the app comes closest.
- While the camera counts, the points on the body wander a little from picture to picture: up to 8% of the picture in a test with one photo. Google's own version does the same.
- Health Connect only gives data from before the last 30 days after a separate permission, and older versions of it not at all. Only the 200 newest activities get their distance and energy.
- Reading while the app is closed needs a separate permission and a recent Health Connect. Android decides the exact moment, about once an hour, and saving the battery can delay it.
- Not every watch gives its phases of sleep, breathing, oxygen or temperature to Health Connect. The page about a night shows what is there.
- Some manufacturers stop apps in the background, which can delay reminders.

## Not built

Recognising exercises with the camera, watch apps, and direct connections with watch brands. The apps do not show buttons for them. See `ROADMAP.md`.
