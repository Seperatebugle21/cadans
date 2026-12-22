# AI and models

**There is no AI model in the app today.** What looks like advice comes from fixed rules, and the app says so.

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

## What could be added

| Idea | Condition |
| --- | --- |
| Counting repetitions with the camera | Check the licence of the pose model; test with real people |
| Conversations with an on-device model | Only where Apple or Android offers one for free; clearly labelled; never able to change data itself |
| Recognising food on a photo | No clearly licensed model was found. Portion sizes from a photo stay a rough guess. |

No option that sends health data to an outside AI service is planned.
