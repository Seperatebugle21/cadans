# AI and models

**Advice comes from fixed rules**, and the app says so. The models that it does use all run on the phone: one finds joints in the camera picture, to count repetitions. One reads the letters on a photo of a label. One sees what lies on a plate. And the language model of the iPhone itself answers questions that the rules do not know.

## The coach

`Coach.kt` compares the user's data with fixed limits. Each insight shows the numbers behind it under "Why am I seeing this?".

| Insight | When |
| --- | --- |
| Low recovery | The recovery estimate is low and rests on enough data |
| Load rises quickly | The 7-day average load is more than 1.4 times the 28-day average |
| Eating too little | Five logged days with less than 90 % of resting energy. Not for minors. |
| Losing weight too fast | More than about 1 % of body weight a week |
| Short sleep | An hour under the goal on average, over at least four nights |
| Varying bedtime | More than an hour of spread |
| Ready for more weight | All sets reached the top of the planned range |
| No progress | Three weeks without improvement |
| A muscle is behind | Fewer weekly sets than the range for your level |
| Little protein or fibre | Below 80 % or 70 % of the target over at least four logged days |
| What goes together | Sleep against energy or training, only with a clear statistical link |

Two of these can carry a proposal: eating 200 kcal more when weight drops too fast, and an extra set for a muscle that is behind. Nothing changes until the user approves, and the app refuses a proposal when the data has changed in the meantime.

### What to do today

The page of the coach starts with one call for the day.

| Call | When |
| --- | --- |
| Train | A routine is planned for today, or it is a good day for the next one |
| Lighter | It is planned, but recovery is low, the load rises quickly or the night was under five hours |
| Take it easy | No fixed days, and one of those three reasons. Or you trained yesterday, and already as often in seven days as you plan for a week. |
| Rest, done, skipped | The plan says so, and names the next training |

### Questions

`Questions.kt` recognises about 50 subjects by their words, in all four languages at once. `CoachTalk.kt` answers with a fixed text and, where permission was given, with the person's own numbers. 197 example questions in the four languages are checked by `CoachTalkTest`, and the sentences for Siri by `VoiceTest`.

- **Safety comes first.** Chest pain, fainting, eating disorders, pregnancy, illness, medicines and injuries are looked at before anything else and always get the same careful text.
- **Food by name.** "Can I still have a banana?" looks the food up and compares it with what is left of the day. The meals it suggests are your own first, then simple combinations of basic foods that fit.
- **It says when it does not know.** The rules never guess.
- **Nothing is kept.** The conversation is only in memory.

### Read aloud, and through Siri

`CoachTalk.say` makes an answer short enough to listen to: what is about this person, without the general explanation, and at most about half a minute. What is about safety is always read to the end.

On an iPhone Siri knows the sentences of [`siri.psv`](../i18n/siri.psv), in the four languages of the app: 137 sentences for nine kinds of questions, and 42 other questions in 111 ways. iOS takes at most ten kinds, so those 42 share the last one. They are the choices of one intent (`CoachQuestion`), and Siri learns their titles and synonyms. `tools/build_siri.py` puts all of it in `SiriQuestions.swift`, `AppShortcuts.strings` and `Localizable.xcstrings`, because Xcode reads the sentences without running the code. An app may have [at most 1,000 sentences](https://developer.apple.com/videos/play/wwdc2023/10102/), with every value of a parameter counted. A reply on the [forum](https://developer.apple.com/forums/thread/807411) says that this is for each language, and Apple itself says "for your entire app". So all languages and synonyms together stay below it, at 996, and the script stops when there are more. The rules answer, not Siri and not a language model. `VoiceTest` checks that every sentence exists in each language and that the coach itself understands it as the same question. Siri knows the app as *Cadans* and, with [`INAlternativeAppNames`](https://developer.apple.com/documentation/sirikit/specifying-synonyms-for-your-app-name), as *Coach*.

Android allows own sentences for the assistant of Google only in [apps from the Play Store](https://developer.android.com/develop/devices/assistant/get-started). So the app offers its questions behind its icon instead, and reads the answer aloud with the voice of the phone. It also accepts "search for … in Cadans" from an assistant that supports it, which was never tried on a phone.

### The menu for a week

`WeekMenu.kt` puts together seven days from what somebody ate and cooked before, and from simple combinations of basic foods. It fits the amounts to the goal of the day, leaves out what somebody does not eat, and sees to it that the days differ. Without a goal, such as under 18, the portions are normal ones.

The fixed texts rest on these sources:

| Subject | Source |
| --- | --- |
| Limits on eating less | [NICE NG246](https://www.nice.org.uk/guidance/NG246/chapter/physical-activity-and-diet), [Murphy and Koehler](https://www.pubmed.gov/34623696/) on losing muscle with a large deficit |
| Protein | [Morton 2018](https://pubmed.ncbi.nlm.nih.gov/28698222/) |
| Water and fibre | [EFSA](https://www.efsa.europa.eu/en/press/news/nda100326) |
| Red and processed meat | [World Cancer Research Fund](https://www.wcrf.org/diet-activity-and-cancer/cancer-prevention-recommendations/limit-red-and-processed-meat/) |
| Caffeine and creatine | [EFSA](https://efsa.europa.eu/en/efsajournal/pub/4102), [ISSN](https://jissn.biomedcentral.com/articles/10.1186/s12970-017-0173-z) |
| Training in the evening | [Stutz 2019](https://pubmed.ncbi.nlm.nih.gov/30374942/) |
| Training with a cold or fever | [Neck check](https://pmc.ncbi.nlm.nih.gov/articles/PMC2532567) |
| Rest between sets | [Singer 2024](https://pubmed.ncbi.nlm.nih.gov/39205815/) |
| How close to failure | [Refalo 2022](https://pubmed.ncbi.nlm.nih.gov/36334240/) and [2024](https://tandfonline.com/doi/full/10.1080/02640414.2024.2321021) |

The step of about 2.5 kg when every set reaches the top number is a common habit in gyms, not something a source proved. No doctor or dietitian has read the texts.

### Questions about a product

`ProductTalk.kt` answers thirteen kinds of questions about a scanned product with fixed rules, and `ProductQuestions.kt` recognises them in the four languages of the app.

| What it says | Rule |
| --- | --- |
| Low, medium or high fat, saturated fat, sugars and salt | The [British guide for labels](https://assets.publishing.service.gov.uk/media/5a80cd03ed915d74e33fc7c5/FoP_Nutrition_labelling_UK_guidance.pdf): per 100 g low up to 3, 1.5, 5 and 0.3 g, high above 17.5, 5, 22.5 and 1.5 g. Half of that for a drink. A large portion with more than 30 % of what an adult needs also counts as high. |
| Rich in protein or fibre | The [European rules for claims](https://food.ec.europa.eu/food-safety/labelling-and-nutrition/nutrition-and-health-claims/nutrition-claims_en): protein from 12 and 20 % of the energy, fibre from 3 and 6 g per 100 g |
| Something for now and then | Nutri-Score D or E, two of saturated fat, sugars and salt high, or a drink with a lot of sugar. Fat by itself does not count, because of nuts and oil. |
| Fine for every day | Nothing high, and Nutri-Score A, B or unknown |
| The less, the better | Alcohol above 0.5 %. For minors and during pregnancy it says no. |
| Whether it fits today or tomorrow | One portion against what is left of the goal. Without a portion on the label it reckons with a glass of 250 ml, 30 g of something above 400 kcal per 100 g, or 100 g. |
| Caffeine | The amount when it is known, the limit of 400 mg a day for adults, and six to eight hours before sleep |

What it does not do:

- It never says that something is safe with an allergy. It says what is listed, what is not known, and to read the label.
- It never calls a product healthy or unhealthy by itself, and never gives a number that is not in the data.
- The British and European pages could not be opened from the build environment. The limits come from search results that quote them, and should be compared with the originals once.

### A challenge from one sentence

`ChallengeReader.kt` looks for numbers, exercises, a rhythm, a length and the names of friends, in the four languages of the app. It has no language model in it, works offline, and says when it cannot make anything of a sentence. The form is always shown before anything starts, and a goal nobody can reach is lowered with a remark.

When these rules find too little on an iPhone with Apple Intelligence, the model of the phone may fill in the same form. The app says so, and the same limits apply.

### The language model of the iPhone

On iOS 26 and later, on an iPhone with Apple Intelligence, [Foundation Models](https://developer.apple.com/documentation/foundationmodels/systemlanguagemodel) is free and works offline. `PhoneModel.swift` uses it under strict conditions:

- only for a question that the rules did not recognise, so never for the safety subjects above
- never under 18
- it gets the analysis as facts, and the instruction to invent no numbers, give no medical advice and never advise eating less than the goal
- the answer is marked as written by the model, with the warning that it can be wrong
- it cannot change data

If the model is missing, refuses or takes longer than 30 seconds, the fixed answer appears. **Its answers have never been checked**: the virtual iPhones of the build do not have the model, so only everything around it is tested. Dutch works since [iOS 26.1](https://9to5mac.com/2025/11/11/ios-26-1-brings-apple-intelligence-to-these-eight-new-languages/).

Android has no such model that every phone offers for free without a download of gigabytes, so it is not used there.

## What goes together

The coach compares days with each other, only for the subjects that somebody allowed:

| Comparison | What is compared |
| --- | --- |
| Sleep and training | Hours of sleep, with how much was lifted the day after, next to what is usual for the same exercises |
| Sleep and energy | Hours of sleep, with the energy in the check-in |
| Sleep and food | Hours of sleep, with the kcal of the day after |
| Food and training | The kcal of a day, with the training of the day after |
| Training and sleep | Days with and without training, with the night that follows |

It says something only when all of this holds: at least 21 days, at least 6 on each side, and a link (Spearman's rank correlation) that stays clear of zero with 99% confidence. Otherwise the page says that nothing shows, or how many days are still missing. Two things that go together do not have to cause each other, and the app says that too. Under 18 there are no comparisons with food.

## The recovery estimate

| Part | Weight | Compared with |
| --- | --- | --- |
| Sleep | 30 % | Your sleep goal |
| Heart rate variability | 25 % | Your own last 28 days, on a log scale |
| Resting heart rate | 15 % | Your own last 28 days |
| Training load | 15 % | Your usual load |
| Check-in | 15 % | Your answers |

At least two parts are needed, and a personal normal needs seven days. Missing parts are left out and the others count for more. The weights are our own choice, not a scientifically validated formula. It is an aid for training, not a medical measurement.

Apple Health stores heart rate variability as SDNN, Health Connect as RMSSD. The two cannot be compared with each other, so switching phones disturbs this part for a few weeks.

## The training plan

`PlanGenerator` makes the first plan after the introduction. It fills templates (full body, upper/lower, push/pull/legs) with exercises for the available equipment. The same answers always give the same plan.

`PlanMaker` makes the plan of *Make a plan for me*, from the muscles, intensity, minutes, days and equipment that somebody chooses. Its rules:

| Subject | Rule |
| --- | --- |
| Dividing the week | Up to three days, every session trains everything that was chosen. With more days the muscles are divided in upper and lower body, or in push, pull and legs. |
| Most days | Six. Three for muscles that work together, and two for a single muscle of a beginner. |
| Sets a week | Never more sets of its own for a muscle than the range for that level: up to 12, 18 or 22 |
| Light | 2 sets of 10 to 15, about 4 repetitions left, 60 to 75 seconds of rest |
| Normal | 2 or 3 sets of 6 to 15, about 2 left, 75 to 120 seconds |
| Hard | 3 or 4 sets, the large movements with 4 to 6 repetitions (3 to 6 to get stronger), about 1 left, up to 3 minutes. Beginners and people under 18 get an extra set instead of fewer than 6 repetitions. |
| Length | Counted as 5 minutes to warm up, 5 seconds for a repetition, the rests, and 2 minutes between exercises |
| Which days | Spread over the week, on days on which somebody often trains (from six workouts in six weeks), around days that already have a routine. Otherwise the weekend stays free. |

When a wish does not fit, the plan says why: fewer days, shorter, a muscle without an exercise of its own, or the same muscles two days in a row. The times and limits are common habits in training, not something a source proved.

`Rearranger` looks for another day for a training that was missed. It tries every day that is left until Sunday, and every way in which the later trainings can make room, and takes the one that costs least: trainings on one day or on days next to each other cost something, and much more when they use the same muscles; moving another training costs a little; so does waiting longer. When even the best way costs too much, the app says that letting the training go is better. Those weights were chosen by hand.

## Counting repetitions with the camera

Marked in the app as still being tried out.

| Step | Android | iPhone |
| --- | --- | --- |
| Find the joints | Google's BlazePose, lite version (5.8 MB), on the LiteRT engine | Body detection of iOS (Vision) |
| Count | The same shared code, `RepCounter.kt` | The same |

Push-ups and squats are followed with the whole body: how far the chest or the hips go down, compared with that person's own size, from the side and from the front. The other exercises follow one joint: the knee for lunges, the hip for deadlifts, the elbow for pressing, pulling and arms, the shoulder for raises. The counter waits until you hold the starting position. After that, a clear move away and back is one repetition. Exercises where this does not work, such as crunches and calf raises, do not offer it.

A push-up or squat that was clearly not deep enough is not counted, and the app says so. When it doubts, it counts. A plank runs until the camera sees that the body touches the floor or that the position is lost.

- **You decide.** The count can be corrected, and only fills in the set after a tap.
- **Privacy.** Each picture is looked at once and then forgotten. Nothing is stored or sent.
- **Licence.** BlazePose is under Apache 2.0, and its [model card](https://storage.googleapis.com/mediapipe-assets/Model%20Card%20BlazePose%20GHUM%203D.pdf) names repetition counting as an intended use.
- **Why not MediaPipe itself?** Its Android package includes a part that sends usage data to Google. The app uses the same models without that package.
- **Tested** with 1,920 simulated sets at different speeds and with faulty pictures, with two photos that MediaPipe analysed as well, and with videos of real people, on 23 December 2026. Somebody counted the repetitions in those videos by hand first. The joints came from BlazePose; Vision on an iPhone was not measured.

| Videos of real people | Repetitions | Missed | Too many | Videos with exactly the right number |
| --- | --- | --- | --- | --- |
| Push-ups, 47 videos | 192 | 28 | 11 | 23, and 40 within one |
| Squats, 33 videos | 90 | 14 | 1 | 24 |
| Lunges, 102 videos | 369 | 77 | 11 | 54 |
| Bench press | 99 | 34 | not measured | not measured |

These are short clips from the internet: often filmed from a bad angle, with people cut off by the edge or a camera that moves. Somebody who puts the phone down as the app asks should do better, but only a few such videos were tried. The clips are not in this repository.

## Reading a label

| Step | Android | iPhone |
| --- | --- | --- |
| Find the letters | [ML Kit text recognition](https://developers.google.com/ml-kit/vision/text-recognition/v2), part of the app, so it works offline | Text recognition of iOS (Vision) |
| Understand them | The same shared code, `FoodLabel.kt` | The same |

The shared code knows tables with one or more columns, running text, values before or below their name, any order, kJ next to kcal, sodium instead of salt, and the words in the languages that stand on labels in Europe. A value that does not fit the others is marked, and the app always asks to compare with the pack.

- **Measured** with the text that Google's cloud service had read from 947 photos of labels, which Open Food Facts keeps. Of 4,268 values 90% were right, 6% wrong and 4% missing. Some of the wrong ones are the fault of what volunteers had filled in. The two readers on the phones themselves were only tried with a few pictures.
- **Privacy.** The photo is read on the phone and then forgotten. ML Kit would send usage data to Google; the parts that do this are taken out of the app (`AndroidManifest.xml`).
- **Licence.** ML Kit is free but not open source.

## A photo of the plate

What lies on it, how many pieces, how many grams and the kcal. Everything happens on the phone, it costs nothing, and the photo is forgotten afterwards.

| Step | How |
| --- | --- |
| Look | The picture part of [SigLIP 2](https://github.com/google-research/big_vision), an open model by Google (Apache 2.0). It says something about the whole photo and about each of its 256 places. |
| Recognise and weigh | A part that was trained for this app, with 2.4 million numbers. For each of 285 foods (`data/plate.tsv`) it gives the chance that it is there, and for each place what lies there, how heavy a square centimetre of it is, and where the middle of a piece is. |
| Read | `PlateReader.kt`, the same on both phones: which foods to say, how the places are divided between them, the grams, the pieces and the kcal. |

The size comes from the plate. The app draws a ring, and somebody says once how big the plate is. Holding the phone at an angle is corrected with the sensor for that.

**Trained with** about 4,400 plates of [Nutrition5k](https://github.com/google-research-datasets/Nutrition5k), of which every ingredient was weighed, photographed from above with a camera that measures height, and from the sides. Then 22,700 photos from the internet with boxes around the food, and 13,900 of dishes with only a name, both from the training part of Open Images. The last round put two dishes on one plate, because a second dish was often missed. No photo of a user was used. The scripts are in [tools/plate](../tools/plate/README.md).

### How good it is

Measured on 25 and 26 December 2026 with the model that is in the apps, on photos that were never trained on.

**505 plates that were really weighed**, the official test part of Nutrition5k, seen straight from above. The model never trained with them, but the scale for the grams was chosen with them:

| | |
| --- | --- |
| kcal of a plate | 25 % off on average, half of them less than 20 % |
| Grams of a plate | 24 % off on average |
| Foods of more than 5 g that it finds, or something of the same kind | 76 of 100 |

For comparison: the makers of Nutrition5k came to [26 % for kcal](https://openaccess.thecvf.com/content/CVPR2021/papers/Thames_Nutrition5k_Towards_Automatic_Nutritional_Understanding_of_Generic_Food_CVPR_2021_paper.pdf) with a flat photo, and trained people who had to guess from a photo to 41 %.

**231 photos from the internet**, of every kind of plate and from every angle. Before the model saw a photo, the AI that builds this app wrote down what lies on it, how many pieces and how much, by looking at it. Nobody weighed those plates and no person checked the list, so the grams and kcal there are themselves an estimate.

| | 124 photos used while improving | 107 photos kept for the end, nothing was changed after them |
| --- | --- | --- |
| The main food of the photo found | 85 of 100 | 93 of 100 |
| All foods found | 72 of 100 | 73 of 100 |
| Found, or among the choices the app shows | 79 of 100 | 75 of 100 |
| Right, of what it says | 85 of 100 | 88 of 100 |
| Pieces: exactly the same number | 44 of 100 | 42 of 100 |
| Pieces: at most one off, or a quarter with many | 64 of 100 | 74 of 100 |
| kcal, half of the photos within | 26 % of the estimate | 26 % of the estimate |

So it helps to fill in a meal quickly, and it does not replace a scale. The app always shows the list first, says when it doubts, and lets you change everything.

- **What nobody can see:** oil, butter and sugar, what lies underneath, and how deep a bowl is.
- **What it does badly:** a food that is not among the 285, small things next to a large dish such as a sauce or some salad, the rice under a curry (it says too little), food that is cut off by the edge, and a heap of pieces on top of each other.
- **Size:** the two files together take about 102 MB on Android and 99 MB on an iPhone.
- **The files for the iPhone count with 32 bits**, as on Android, on the processor or the graphics of the phone. A first version counted with 16 bits. No number above 65,504 fits in that, the open model went far over it on the way, and the amounts came out wrong. `export_eyes_iphone.py` also writes the model so that nothing comes above about 2,000. A test on both phones compares the answer for one photo with what was measured. It has only run on virtual iPhones, not on a real one.
- **Not measured:** plates photographed by people with this app.

## Muscle map

`Fatigue.kt` adds up what each muscle did in the last four days, in hard sets, also as a helper in other exercises and in sports. After a few sets a muscle needs a day to a day and a half, after many up to three days and a half. That follows what studies find on average. Nothing is measured, and the page says so.

## Guided sessions

`SessionMaker.kt` chooses the exercises by rules: what belongs in this kind of session, in a fixed order, what fits the level and the time, and both sides of the body. No teacher has looked at the result.

## What could be added

| Idea | Condition |
| --- | --- |
| Recognising the exercise or judging form | Counting misses too many repetitions for that. Wrong advice about form can hurt. |
| The same on Android | When phones offer a model for free without a large download |

No option that sends health data to an outside AI service is planned.
