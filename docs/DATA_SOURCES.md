# Data sources

| What | Source | Licence | In the app |
| --- | --- | --- | --- |
| Branded products | [Open Food Facts](https://world.openfoodfacts.org), export of 21 December 2026 | [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/) | 107,590 products from Belgium and neighbouring countries to search in, and 1,391,138 more that the scanner knows. Together 1,498,728 barcodes. Of 45,784 only the name is known. |
| Everything about a scanned product | [Open Food Facts](https://openfoodfacts.github.io/openfoodfacts-server/api), looked up live and only when allowed | ODbL 1.0 | Ingredients, allergens, traces, additives, Nutri-Score, NOVA group, environmental score, labels, origin and up to 28 more values |
| Basic foods | [USDA FoodData Central](https://fdc.nal.usda.gov), SR Legacy, April 2018 | Public domain | Generic foods, with own translations of common names |
| Dishes | [USDA FNDDS](https://fdc.nal.usda.gov) 2021-2023, October 2024 | Public domain | 598 dishes with a name in four languages and 2217 more in English |
| Belgian and other European dishes | Own recipes in `data/dishes.tsv`, worked out from the USDA foods | This project | 65 dishes, such as stoemp, stoofvlees and waterzooi. An average way to make them. |
| Everyday European foods | The middle value of all matching products in [Open Food Facts](https://world.openfoodfacts.org) | ODbL 1.0 | 104 foods without a brand, such as speculoos and américain |
| Products that people add | People who use the app, approved by an admin | Theirs to share: only facts from the label | In the list of the next build, and on every phone in between |
| Moving drawings of the exercises | Own work, made by `tools/drawings` | This project | One for each of the 2569 exercises. Some that look the same share one. |
| Explanations of the exercises | Own texts in `data/guides`, in four languages | This project | One for each exercise. Exercises that are done in the same way share one. |
| Weights of ingredients | Own table `data/kitchen.tsv` | This project | How much a spoon, a cup, an onion or a clove of garlic usually weighs, for recipes from a link |
| QR codes | [ZXing](https://github.com/zxing/zxing) and [zxing-cpp](https://github.com/zxing-cpp/zxing-cpp) on Android, Core Image and Vision on an iPhone | Apache 2.0; part of iOS | Drawing and reading the code of a friend |
| Reading a label | [ML Kit text recognition](https://developers.google.com/ml-kit/vision/text-recognition/v2) on Android, Vision on an iPhone | Free, but not open source; part of iOS | Works on the phone. See `AI_MODELS.md`. |
| Recognising a plate: what a picture shows | [SigLIP 2](https://github.com/google-research/big_vision) by Google, ViT-B/16 for pictures of 256 by 256 | Apache 2.0 | The first of the two models for a photo of a plate, made smaller for a phone. See `AI_MODELS.md`. |
| Recognising a plate: grams | [Nutrition5k](https://github.com/google-research-datasets/Nutrition5k) by Google: about 5,000 plates of which every ingredient was weighed | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | Trained the second model. The pictures themselves are not in the app. |
| Recognising a plate: more foods and places | [Open Images](https://storage.googleapis.com/openimages/web/index.html), pictures with boxes and labels around food | Labels by Google CC BY 4.0, pictures listed as CC BY 2.0 | Trained the second model, and tested both. The pictures themselves are not in the app. |
| What a photo of a plate can show | Own list `data/plate.tsv` | This project | 285 foods, with a usual portion, the weight of one piece, how heavy it lies on a plate, and what it looks like |
| Map behind a route on Android | [OpenStreetMap](https://www.openstreetmap.org/copyright), only after somebody turns it on | ODbL 1.0 | The iPhone uses the maps of Apple |
| Sounds during a training | Own work, made by `tools/make_sounds.py` | This project | Three short tones |
| Exercises | [free-exercise-db](https://github.com/yuhonas/free-exercise-db) and own additions | Unlicense | 2569 exercises: names, muscles, equipment, level. 1650 of them are own work in `tools/drawings/own_*.py`. |
| The film on the page for friends | The app itself. One photo of a plate: ["Omelet With Cheese"](https://www.flickr.com/photos/startcooking/2759721723) by Kathy Maister, cut to a square. The voice: [Kokoro](https://huggingface.co/hexgrad/Kokoro-82M). The music and the sounds are our own. | Photo [CC BY 2.0](https://creativecommons.org/licenses/by/2.0/), voice Apache 2.0 | The film. None of it is in the apps. |

© Open Food Facts contributors. The adapted extracts are in `data/foods_off.tsv.gz`, `data/foods_staples.tsv` and `data/barcodes_off.tsv.xz` and are available under the ODbL.

## Quality

- Products whose energy does not fit their protein, carbs and fat are left out at import.
- Estimated vitamins and minerals are removed. The app shows "unknown" instead of a guess.
- A product that was entered per portion instead of per 100 g, with all values scaled alike, cannot be detected. Compare with the package when something looks odd.
- Volunteers fill in Open Food Facts. The page of a product says so, shows when it was last changed, and points to the label for allergies.
- USDA foods and dishes are American; composition differs a little from European food. A dish is an average: how much butter or oil went into yours can change the kcal a lot.

`data/README.md` explains the files and how to refresh them.

## Formulas

| Calculation | Method |
| --- | --- |
| Resting energy | Mifflin-St Jeor |
| Estimated one-repetition maximum | Mean of Epley and Brzycki, for sets of up to 12 repetitions; repetitions in reserve count as repetitions |
| Progress | Double progression: first repetitions, then weight |
| Training load | Minutes times effort (session RPE, Foster). A 7-day weighted average against a 28-day one. |
