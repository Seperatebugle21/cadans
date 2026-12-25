# Reference data

These text files are the source of the read-only databases in the apps. `tools/build_catalog.py`
turns them into `build/catalog/generic.db` and `build/catalog/off.db`.

| File | Source | Licence |
| --- | --- | --- |
| `foods_off.tsv.gz` | [Open Food Facts](https://world.openfoodfacts.org), export of 21 December 2026 | [Open Database License 1.0](https://opendatacommons.org/licenses/odbl/1-0/); contents under the [Database Contents License](https://opendatacommons.org/licenses/dbcl/1-0/) |
| `barcodes_off.tsv.xz` | The same export: 1.4 million more products for the scanner, with only the values on every label | The same |
| `foods_generic.tsv.gz` | [USDA FoodData Central](https://fdc.nal.usda.gov), SR Legacy, April 2018 | Public domain (CC0) |
| `generic_names.tsv` | Own translations of common food names | This project |
| `foods_dishes.tsv.gz` | [USDA FNDDS](https://fdc.nal.usda.gov) 2021-2023, October 2024: dishes as people eat them | Public domain (CC0) |
| `dishes.tsv` | Which of those dishes get a name in four languages, and 65 own recipes for what is not in there, such as stoemp | This project |
| `foods_staples.tsv` | Everyday European foods: for each one the middle value of all products in the Open Food Facts export that carry its name | The same as `foods_off.tsv.gz` |
| `staples.tsv` | The names of those foods, and the words that find their products | This project |
| `plate.tsv` | What the app can recognise on a photo of a plate, with usual portions and weights of a piece | This project |
| `exercises.tsv` | [free-exercise-db](https://github.com/yuhonas/free-exercise-db): names, muscles, equipment and level only | Published under the Unlicense |
| `exercises_own.tsv`, `exercise_names.tsv`, `exercises_timed.tsv` | Own additions, translations and which exercises are held instead of repeated. Most own exercises stand in `tools/drawings/own_*.py`, together with their drawing. | This project |
| `kitchen.tsv` | What spoons, cups and pieces of an ingredient usually weigh, and the words for them in four languages. The column `also` holds other names for the same thing. | This project |
| `guides/*.txt` | How to do every exercise and what to watch out for, in four languages. `rules.txt` says which text goes with which name, and `tools/guides.py` shows the result. | This project |

**© Open Food Facts contributors.** `foods_off.tsv.gz`, `barcodes_off.tsv.xz` and `foods_staples.tsv` are adapted extracts. `barcodes_off.tsv.xz` holds products from all of Europe, or only a name when the values cannot be trusted. `foods_off.tsv.gz` holds products sold in
Belgium plus popular products from neighbouring countries, without rows that fail plausibility
checks. As the ODbL requires, these adapted databases are themselves available under the ODbL. They are kept in
their own file and are not merged with the other sources.

## Choices worth knowing

- **Computed vitamins and minerals are left out.** Most micronutrients in the Open Food Facts export
  are estimated from ingredient lists. They can be recognised by their many decimals. The app shows
  such a value as unknown.
- **No instruction texts or photos** from free-exercise-db are used, because their origin is not
  documented. The explanations in the app are our own.

## Refreshing

```sh
tools/import_open_food_facts.py en.openfoodfacts.org.products.csv.gz
tools/import_usda.py FoodData_Central_sr_legacy_food_json_2018-04.json
tools/import_fndds.py surveyDownload.json
tools/import_staples.py
tools/import_exercises.py exercises.json
tools/build_catalog.py
```
