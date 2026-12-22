# AI and models

**Advice comes from fixed rules**, and the app says so. There are two models, and both run on the phone: one finds joints in the camera picture, to count repetitions. The other is the language model of the iPhone itself, for questions that the rules do not know.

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

`Questions.kt` recognises about 45 subjects by their words, in all four languages at once. `CoachTalk.kt` answers with a fixed text and, where permission was given, with the person's own numbers. About 185 example questions in the four languages are checked by `CoachTalkTest`.

- **Safety comes first.** Chest pain, fainting, eating disorders, pregnancy, illness, medicines and injuries are looked at before anything else and always get the same careful text.
- **Food by name.** "Can I still have a banana?" looks the food up and compares it with what is left of the day. The meals it suggests are your own first, then simple combinations of basic foods that fit.
- **It says when it does not know.** The rules never guess.
- **Nothing is kept.** The conversation is only in memory.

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

`PlanGenerator` fills templates (full body, upper/lower, push/pull/legs) with exercises for the available equipment. The same answers always give the same plan.

## Counting repetitions with the camera

Marked in the app as still being tried out.

| Step | Android | iPhone |
| --- | --- | --- |
| Find the joints | Google's BlazePose, lite version (5.8 MB), on the LiteRT engine | Body detection of iOS (Vision) |
| Count | The same shared code, `RepCounter.kt` | The same |

The counter follows one joint: the knee for squats and lunges, the hip for deadlifts, the elbow for pressing, pulling and arms, the shoulder for raises. It waits until you hold the starting position. After that, a clear move away and back is one repetition. Exercises where this does not work, such as crunches and calf raises, do not offer it.

- **You decide.** The count can be corrected, and only fills in the set after a tap.
- **Privacy.** Each picture is looked at once and then forgotten. Nothing is stored or sent.
- **Licence.** BlazePose is under Apache 2.0, and its [model card](https://storage.googleapis.com/mediapipe-assets/Model%20Card%20BlazePose%20GHUM%203D.pdf) names repetition counting as an intended use.
- **Why not MediaPipe itself?** Its Android package includes a part that sends usage data to Google. The app uses the same models without that package.
- **Tested** with 1,920 simulated sets at different speeds and with faulty pictures, and with two photos that MediaPipe analysed as well. **Not yet tested with real people**, so the accuracy in a gym is unknown.

## What could be added

| Idea | Condition |
| --- | --- |
| Recognising the exercise or judging form | First show that counting works with real people. Wrong advice about form can hurt. |
| The same on Android | When phones offer a model for free without a large download |
| Recognising food on a photo | No clearly licensed model was found. Portion sizes from a photo stay a rough guess. |

No option that sends health data to an outside AI service is planned.
