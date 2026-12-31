# Cadans

An app for training, food, sleep and recovery, for Android and iPhone.

It works without an account and without internet. There are no ads, no trackers and no subscription. Your data stays on your phone; if you turn on sync, it is encrypted before it leaves.

> **Status: first version, only used by a few people yet.** `PROJECT_STATUS.md` says exactly what works, what was tested and what is missing.

## What it does

- **Training**: 2569 exercises with a moving drawing and a short explanation each, a plan based on your answers, sets with supersets, warm-ups, drop sets and effort, a rest timer on the lock screen, trainings that you fill in afterwards, a page with your progress, records and charts, a map of your muscles, and guided yoga, stretching and core with a voice
- **Food**: 107,000 products to search in, a scanner that knows 1.5 million barcodes, a photo of the label for what is not in the list, a photo of your plate that estimates what lies on it, recipes from a link, a menu for the week with a shopping list, and vitamins and minerals. Unknown values are shown as unknown.
- **Health**: sleep, heart rate, weight and activities from Apple Health or Health Connect, a recovery estimate that shows how it was made, and a map of which muscles are tired
- **Coach**: what to do today, a full analysis, what goes together in your sleep, training and food, and answers to your questions, from fixed rules with your own numbers. It asks before it changes anything. On an iPhone you can ask it through Siri.
- **Friends**: only through a code, with challenges that forgive an ill week and routines that you send each other. Off until the owner sets up a server, and nobody sees more than you choose.
- **Everything else**: widgets, reminders, reports, automatic encrypted backups, encrypted sync, and Dutch, English, French and German

Under 18 there are no calorie or weight targets. The app gives no medical advice.

## Try it

The [newest version](../../releases/latest) has an APK for Android and an IPA for the iPhone, and [one page](https://seperatebugle21.github.io/cadans/) explains to friends how to install them. The IPA is not signed. AltStore, SideStore, Flare Store, ESign, Feather and Scarlet can read a source with every new version. `docs/DEPLOYMENT.md` explains all of this. Every new APK installs over the one before it, and the app says when there is a new one.

## Work on it

```sh
python3 tools/build_catalog.py          # once
./gradlew :shared:jvmTest               # rules and storage
./gradlew :androidApp:installDebug      # Android
cd iosApp && xcodegen generate          # iPhone, then open Cadans.xcodeproj
```

| Read | For |
| --- | --- |
| [Status](PROJECT_STATUS.md) and [roadmap](docs/ROADMAP.md) | Where it stands and what comes next |
| [User guide](docs/USER_GUIDE.md) | How to use the app |
| [Deployment](docs/DEPLOYMENT.md) | Installing, signing, turning on accounts |
| [Architecture](docs/ARCHITECTURE.md), [database](docs/DATABASE.md), [API](docs/API.md) | How it is built |
| [Testing](docs/TESTING.md), [limitations](docs/KNOWN_LIMITATIONS.md) | What was and was not checked |
| [Privacy](docs/PRIVACY.md), [security](docs/SECURITY.md) | What happens with data |
| [Research](docs/RESEARCH.md), [AI](docs/AI_MODELS.md), [data sources](docs/DATA_SOURCES.md), [brand](docs/BRAND.md) | Why it is the way it is |

## Licences

Product data © [Open Food Facts](https://world.openfoodfacts.org) contributors, [ODbL](https://opendatacommons.org/licenses/odbl/1-0/). See [data sources](docs/DATA_SOURCES.md). The project itself has no licence yet: the owner still has to choose one.
