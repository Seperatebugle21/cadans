# AI and models

**Advice never comes from an AI model.** It comes from fixed rules, and the app says so. The only model is the one that finds joints in the camera picture, to count repetitions. Everything runs on the device.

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
| Conversations with an on-device model | Only where Apple or Android offers one for free; clearly labelled; never able to change data itself |
| Recognising food on a photo | No clearly licensed model was found. Portion sizes from a photo stay a rough guess. |

No option that sends health data to an outside AI service is planned.
