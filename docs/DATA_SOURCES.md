# Data sources

| What | Source | Licence | In the app |
| --- | --- | --- | --- |
| Branded products | [Open Food Facts](https://world.openfoodfacts.org), export of 21 December 2026 | [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/) | 107,590 products from Belgium and neighbouring countries |
| Everything about a scanned product | [Open Food Facts](https://openfoodfacts.github.io/openfoodfacts-server/api), looked up live and only when allowed | ODbL 1.0 | Ingredients, allergens, traces, additives, Nutri-Score, NOVA group, environmental score, labels, origin and up to 28 more values |
| Basic foods | [USDA FoodData Central](https://fdc.nal.usda.gov), SR Legacy, April 2018 | Public domain | Generic foods, with own translations of common names |
| Exercises | [free-exercise-db](https://github.com/yuhonas/free-exercise-db) and own additions | Unlicense | 919 exercises: names, muscles, equipment, level |

© Open Food Facts contributors. The adapted extract is in `data/foods_off.tsv.gz` and is available under the ODbL.

## Quality

- Products whose energy does not fit their protein, carbs and fat are left out at import.
- Estimated vitamins and minerals are removed. The app shows "unknown" instead of a guess.
- A product that was entered per portion instead of per 100 g, with all values scaled alike, cannot be detected. Compare with the package when something looks odd.
- Volunteers fill in Open Food Facts. The page of a product says so, shows when it was last changed, and points to the label for allergies.
- USDA foods are American; composition differs a little from European food.

`data/README.md` explains the files and how to refresh them.

## Formulas

| Calculation | Method |
| --- | --- |
| Resting energy | Mifflin-St Jeor |
| Estimated one-repetition maximum | Mean of Epley and Brzycki, for sets of up to 12 repetitions; repetitions in reserve count as repetitions |
| Progress | Double progression: first repetitions, then weight |
| Training load | Minutes times effort (session RPE, Foster). A 7-day weighted average against a 28-day one. |
