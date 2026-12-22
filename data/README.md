# Reference data

These text files are the source of the read-only databases in the apps. `tools/build_catalog.py`
turns them into `build/catalog/generic.db` and `build/catalog/off.db`.

| File | Source | Licence |
| --- | --- | --- |
| `foods_off.tsv.gz` | [Open Food Facts](https://world.openfoodfacts.org), export of 21 December 2026 | [Open Database License 1.0](https://opendatacommons.org/licenses/odbl/1-0/); contents under the [Database Contents License](https://opendatacommons.org/licenses/dbcl/1-0/) |
| `foods_generic.tsv.gz` | [USDA FoodData Central](https://fdc.nal.usda.gov), SR Legacy, April 2018 | Public domain (CC0) |
| `generic_names.tsv` | Own translations of common food names | This project |
| `exercises.tsv` | [free-exercise-db](https://github.com/yuhonas/free-exercise-db): names, muscles, equipment and level only | Published under the Unlicense |
| `exercises_own.tsv`, `exercise_names.tsv`, `exercises_timed.tsv` | Own additions, translations and which exercises are held instead of repeated | This project |

**© Open Food Facts contributors.** `foods_off.tsv.gz` is an adapted extract: products sold in
Belgium plus popular products from neighbouring countries, without rows that fail plausibility
checks. As the ODbL requires, this adapted database is itself available under the ODbL. It is kept in
its own file and is not merged with the other sources.

## Choices worth knowing

- **Computed vitamins and minerals are left out.** Most micronutrients in the Open Food Facts export
  are estimated from ingredient lists. They can be recognised by their many decimals. The app shows
  such a value as unknown.
- **No instruction texts or photos** from free-exercise-db are used, because their origin is not
  documented. The technique cues in the app are our own.

## Refreshing

```sh
tools/import_open_food_facts.py en.openfoodfacts.org.products.csv.gz
tools/import_usda.py FoodData_Central_sr_legacy_food_json_2018-04.json
tools/import_exercises.py exercises.json
tools/build_catalog.py
```
