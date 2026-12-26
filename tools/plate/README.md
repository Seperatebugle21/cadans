# How the plate model was made

These are the scripts behind the photo of a plate. They were written to be run one after the other on one computer with four cores, and they are kept so that the model can be checked and made again. The app does not need them. What the model does and how good it is stands in [AI_MODELS](../../docs/AI_MODELS.md).

Nothing of a user was used. The scripts fetch their own material, and none of it is in this repository, except one photo for the tests (`androidApp/src/androidTest/assets/SOURCES.md`).

The scripts were tidied up after they were used, and were not run from start to end again after that. Expect to fix a path here and there.

## What you need

- Python 3.11 with `numpy`, `opencv-python-headless`, `tensorflow-cpu`, `openvino` and `sentencepiece`. For the last steps `ai-edge-quantizer` and `coremltools`, each in an environment of its own.
- About 25 GB of free disk, 16 GB of memory and half a day. No graphics card.
- An own working folder. Every script reads and writes `n5k/`, `oi/`, `dish/`, `test/`, `w/` and `out/` in the folder where it is started.

| Material | Where it goes |
| --- | --- |
| [Nutrition5k](https://github.com/google-research-datasets/Nutrition5k): the two `dish_metadata_cafe*.csv`, `ingredients_metadata.csv`, the lists for training and test, and of every plate the picture from above, its depth and some pictures of the cameras on the side | `n5k/`, pictures in `n5k/over`, `n5k/depth` and `n5k/side` |
| [SigLIP 2](https://github.com/google-research/big_vision), ViT-B/16 for 256 by 256, as `.npz`, with its list of words | see the top of `open_model.py` |
| The lists of classes and boxes of [Open Images](https://storage.googleapis.com/openimages/web/index.html) | fetched by `boxes.py`, `pictures.py`, `dish_labels.py` and `dishes.py` |

## The steps

| Step | Script | Result |
| --- | --- | --- |
| 1 | `weighed.py` | Reads what was weighed on each plate |
| 2 | `open_model.py` | The open model: what it sees in a picture, and what it makes of a word |
| 3 | `words.py`, `app_foods.py`, `app_values.py` | The 285 foods of `data/plate.tsv` as the open model knows them, with their kcal |
| 4 | `boxes.py`, `pictures.py`, `dish_classes.py`, `dish_labels.py`, `dishes.py` | Chooses and fetches pictures of food, only from the training part of Open Images |
| 5 | `faster.py`, `squeeze.py`, `point.py`, `start.py` | The open model in a form that a processor runs quickly; 384 instead of 768 numbers for each place; what a single place says about a word; and how to turn that into a first chance |
| 6 | `see.py over`, `side`, `oi`, `dish` | Cuts, turns, tilts and recolours the pictures and keeps what the open model sees in them, so that it runs only once |
| 7 | `heights.py` | How high the food lies at each place, from the depth camera |
| 8 | `train.py` | Trains the head (`head.py`) |
| 9 | `export_eyes.py`, `smaller.py`, `export_eyes_iphone.py`, `export_food.py`, `export_iphone.py` | The four files for the phones |
| 10 | `golden.py <head> m356 1.05 0.92` | The photo and the expected answer for the tests on both phones |
| 11 | `check_iphone.py` | Counts the two files for the iPhone after on a computer, with 16 and with 32 bits. Both have to give nearly the same |

`foods.py` and `reader.py` do the same as `PlateReader.kt` in the app. Whoever changes a number in one has to change it in the other.

## Measuring

`measure.py <head> A` reads the photos of `test/truth.txt` and compares them with what somebody wrote down beforehand: what lies on the plate, how much, and how many pieces. `plates` behind it adds the 505 plates of the official test part of Nutrition5k, which were weighed and never used for training. `crops.py` and `see_test.py` prepare the photos.

A line of `truth.txt` is a photo, the place and size of the plate on it, how wide the plate is in cm, how flat it looks, and the foods. `=150x2` means 150 g in two pieces, and `/` stands between names that are both right:

```
m235|.50 .40 .52|27|.6|Fried egg=100x2;Pork sausage, fried=150x2
```
