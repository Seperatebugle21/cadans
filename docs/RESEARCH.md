# Research

Done on 21 and 22 December 2026. Prices, limits and terms change, so check a source before you rely on it. Statements marked **unconfirmed** could not be checked against a first-hand source.

## What this led to

| Question | Decision | Main reason |
| --- | --- | --- |
| How to build for two platforms | Native interfaces (SwiftUI and Jetpack Compose) on one shared Kotlin core | Widgets, live activities, health data and platform design need native code anyway. Rules and storage are written and tested once. |
| Backend | Supabase, used as plain Postgres with access rules in the database | Free to start, open source, can be hosted by yourself. The app never depends on a Supabase-only feature for its data. |
| Coach | Fixed rules that show their numbers | Works on every phone, offline and for free. It cannot invent facts, and is not presented as a language model. |
| Food data | Open Food Facts plus USDA, bundled in the app | The only large, legally reusable source with Belgian products. Works offline. |
| Exercise data | free-exercise-db (names, muscles, equipment) plus own additions | Openly licensed. Its photos and instructions are left out because their origin is unclear. |
| Wearables | Apple Health and Health Connect first | They already combine data from most watches, at no cost and without a partner contract. |

## Competitors

Many comparisons online are written by competitors, so treat the details as indications.

| App | What people value | What they complain about | Sources |
| --- | --- | --- | --- |
| MyFitnessPal | Very large food database | The barcode scanner moved behind payment in 2022 | [Slashdot](https://news.slashdot.org/story/22/08/25/1955238/myfitnesspal-paywalls-barcode-scanner-that-made-counting-calories-easy), [review analysis](https://unstar.app/blog/is-myfitnesspal-premium-worth-it-paywall-app-reviews-2026) |
| Cronometer | Micronutrients, verified data | Ads in the free version; Gold costs about $59.99 a year | [comparison 1](https://calorie-trackers.com/compare/cronometer-vs-macrofactor/), [comparison 2](https://gainframe.app/blog/cronometer-vs-macrofactor/) |
| MacroFactor | Targets that adapt to your weight trend | No free version; about $71.99 a year | [own comparison](https://macrofactor.com/macrofactor-vs-cronometer/) |
| Hevy and Strong | Fast logging of sets | Free versions limit routines or history (sources disagree on the exact limits) | [Hevy](https://www.hevyapp.com/compare/strong/), [RepReturn](https://repreturn.com/strong-app-vs-hevy/), [Sensai](https://www.sensai.fit/blog/strong-app-review-2026) |
| Fitbod | Plans made for you | About $15.99 a month or $95.99 a year; unclear why it picks something | [Sensai](https://www.sensai.fit/blog/fitbod-review-2026), [App Store](https://apps.apple.com/app/id1041517543), [Trustpilot](https://www.trustpilot.com/review/fitbod.me) |
| Watches with a readiness score | One number in the morning | The score cannot be checked or explained | [Gadgets & Wearables](https://gadgetsandwearables.com/2026/09/21/wearable-readiness-scores-science/), [CTS](https://trainright.com/training-readiness-recovery-score-wearable-device/), [review article](https://www.degruyterbrill.com/document/doi/10.1515/teb-2025-0001/html?lang=de) |

Strava, Garmin Connect+ and the Apple Health app itself were **not researched**: the search results were unusable.

What this app does differently as a result: the scanner and history are free, the recovery score shows every part it is made of, and an unknown nutrient is shown as unknown.

## Technology

| Option | For | Against |
| --- | --- | --- |
| **Kotlin Multiplatform core with native screens** (chosen) | One tested core; real platform design; full access to widgets and health data | Two interfaces to maintain; Kotlin reaches Swift through Objective-C headers |
| Flutter | One interface | Draws its own controls. One source reports no official Liquid Glass support as of 18 November 2026. Widgets and live activities still need native code. |
| React Native | One interface with native controls | Widgets, live activities and background work need native modules |
| Two separate native apps | Simplest per platform | Every rule written and tested twice |

Sources, mostly blogs and therefore provisional: [Shorebird](https://shorebird.dev/blog/flutter-vs-kotlin-multiplatform), [Tech Insider](https://tech-insider.org/kotlin-multiplatform-vs-flutter-vs-react-native-2026/). First-hand: [Kotlin 2.5.0](https://kotlinlang.org/docs/whatsnew25.html), [Swift export](https://kotlinlang.org/docs/native-swift-export.html), [Compose Material 3](https://developer.android.com/jetpack/androidx/releases/compose-material3), [Android Live Updates](https://developer.android.com/develop/ui/views/notifications/live-update).

## Backend

| Option | Free allowance | Notes |
| --- | --- | --- |
| **Supabase** (chosen) | 500 MB database, [1 GB for files](https://supabase.com/pricing), 5 GB traffic, 50,000 monthly users, 2 projects. A project pauses after a week without use. | Paid from $25 a month. Open source. [Prices](https://supabase.com/pricing), [billing](https://supabase.com/docs/guides/platform/billing-on-supabase) |
| Firebase | Free Spark plan | No SQL, closed source |
| PocketBase | Free software | You run the server yourself |
| Appwrite | Free plan or your own server | Smaller ecosystem than Postgres |

Comparisons: [UI Bakery](https://uibakery.io/blog/supabase-alternatives), [Appwrite](https://appwrite.io/blog/post/open-source-baas-alternatives.md).

## AI on the device

| Option | Status | Consequence |
| --- | --- | --- |
| Apple Foundation Models | Free, on the device, only on hardware with Apple Intelligence. [WWDC26](https://developer.apple.com/wwdc26/guides/ios/), [Apple ML research](https://machinelearning.apple.com/research/apple-foundation-models-2025-updates) | Possible later as an extra. Dutch support is **unconfirmed**. |
| LiteRT-LM on Android | Kotlin version stable; Gemma 4 E2B is 2.58 GB. [Overview](https://developers.google.com/edge/litert-lm/overview) | A large download for a small gain. Licence terms of the model are **unconfirmed**. |
| MediaPipe Pose Landmarker | 33 body points on the device. [Documentation](https://developers.google.com/edge/mediapipe/solutions/vision/pose_landmarker) | Used for counting repetitions; the counting itself is own work. Apache 2.0 according to the [model card](https://storage.googleapis.com/mediapipe-assets/Model%20Card%20BlazePose%20GHUM%203D.pdf). The Android package brings a sender of usage data (`transport-backend-cct`), so the app runs the models directly on LiteRT. |
| Food recognition | No ready, clearly licensed mobile model was found. See [this study](https://preprints.jmir.org/preprint/116178) for the accuracy problems. | Not built. The barcode scanner and search are more reliable. |

No paid AI service is used, and no health data leaves the device for AI.

## Wearables

| Source | Finding |
| --- | --- |
| Apple Health, Health Connect | Free, on the device, built in |
| Fitbit | The old Web API ended in 2026; the [Google Health API](https://developers.google.com/health/about) replaces it. See also [Fitbit](https://dev.fitbit.com/build/) and [Google Fit migration](https://developer.android.com/health-and-fitness/health-connect/migration/fit). |
| Garmin | Needs admission to a [developer program](https://developer.garmin.com/gc-developer-program/program-faq/); [new applications were reported as paused](https://the5krunner.com/2026/09/14/garmin-developer-api-access-paused/) |
| Oura | Up to 10 users before approval, active membership needed, and the 2026 agreement restricts AI use. [Oura](https://support.ouraring.com/hc/en-us/articles/4415266939155-The-Oura-API), [Terra](https://tryterra.co/blog/oura-api-ai-apps-access-permissions-commercial-restrictions) |
| WHOOP | Free, needs a device, 10 members during development. [Terms](https://developer.whoop.com/api-terms-of-use/), [support](https://developer.whoop.com/docs/developing/support) |
| Samsung Health | Reading works in developer mode; distribution needs [partner approval](https://developer.samsung.com/health/data/guide/app-verification.html) |

Direct connections with a brand therefore need an application by the owner of the app. Until then, most of these watches can pass their data on through Apple Health or Health Connect.

## Data and licences

| Data | Licence | Duty |
| --- | --- | --- |
| [Open Food Facts](https://openfoodfacts.github.io/openfoodfacts-server/api) | [ODbL](https://wiki.openfoodfacts.org/ODBL_License) | Name the source; share the adapted database under the same licence. It is a separate file for that reason. [Conditions](https://support.openfoodfacts.org/help/en-gb/12-api-data-reuse/94-are-there-conditions-to-use-the-api) |
| [USDA FoodData Central](https://fdc.nal.usda.gov) | Public domain | None |
| [free-exercise-db](https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/README.md) | Unlicense | None, but there is an [open question about its images](https://github.com/yuhonas/free-exercise-db/issues/12), so they are not used |
| Funnel Display (all text in the apps) | SIL OFL 1.1 | Licence text is in `licences/` |

The bundled Open Food Facts extract has 107,590 products. For 107,242 of them (99.7 %) the energy fits the protein, carbs, fat and other listed parts. Most of the rest are beers.

## Privacy and age

- Belgium set the age at which someone can agree to an online service alone at 13: [Linklaters](https://www.linklaters.com/en/insights/data-protected/data-protected---belgium), [DLA Piper](https://www.dlapiperdataprotection.com/index.html?t=law&c=BE). France uses 15. The app uses 16 for every other country.
- Health data is a special category under the GDPR. The app therefore works without an account, and synced data is encrypted before it leaves the device.

This is not legal advice. Have a lawyer check the privacy texts before a public release.

## Asking by voice

| Phone | What is possible | Source |
| --- | --- | --- |
| iPhone | Own sentences for Siri with App Shortcuts, at most ten kinds and [a thousand sentences](https://developer.apple.com/videos/play/wwdc2023/10102/) for the whole app, with the name of the app in every sentence. A second name for the app is allowed. Free, and it works without the App Store. | [Apple](https://developer.apple.com/documentation/appintents/app-shortcuts), [names](https://developer.apple.com/documentation/sirikit/specifying-synonyms-for-your-app-name) |
| Android | Own questions for the assistant of Google only for apps on Google Play. Questions behind the icon of the app are always possible. | [Google](https://developer.android.com/develop/devices/assistant/get-started) |

Developers [report](https://developer.apple.com/forums/thread/850345) that Siri in Dutch sometimes chooses another app. That can only be seen on a phone.

## Costs

| Item | Cost |
| --- | --- |
| Building and testing on GitHub | Free for a public repository on standard machines. In a private repository a Mac minute counts tenfold. [GitHub](https://docs.github.com/en/billing/concepts/product-billing/github-actions) |
| Supabase | Free to start, $25 a month for a project that does not pause |
| Google Play or free distribution on Android | $25 once for full distribution, or a free account for up to 20 devices. Checks on who made an app started on 30 September 2026 in four countries and follow worldwide in 2027. [Google](https://developer.android.com/developer-verification/guides), [help](https://support.google.com/android-developer-console/answer/16561738) |
| Apple Developer Program | $99 a year is the commonly known price, **unconfirmed** here. Needed for the App Store, TestFlight and a build that keeps working. |
| AI services | None |

Nothing paid has been activated.

## Risks

| Risk | What is done about it |
| --- | --- |
| Food data entered by volunteers contains mistakes | Values that do not add up are left out at import; the source is shown; unknown stays unknown |
| A lost recovery code makes synced data unreadable | A code by e-mail opens the data on a new phone. Who turns that off sees the recovery code on every signed-in device. |
| Advice that harms someone | Fixed limits on energy targets, no calorie or weight targets for minors, no diagnosis |
| A free Supabase project pauses | The app keeps working offline and syncs later |
| Two interfaces drift apart | Rules, texts and calculations live in the shared core; both apps have a test that opens every screen |
