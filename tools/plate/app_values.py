import sqlite3, json, numpy as np
import os

CADANS = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
c = sqlite3.connect(CADANS + "/build/catalog/generic.db")
print(c.execute("select nutrients from food limit 1").fetchone()[0][:200])
A = np.load("w/app.npz")
plate = (
    [l.split("\t") for l in c.execute("select data from extra where name='plate'").fetchone()[0].decode().split("\n") if l]
    if "extra" in [r[0] for r in c.execute("select name from sqlite_master")]
    else None
)
o = []
for n, r in enumerate(plate):
    x = json.loads(c.execute("select nutrients from food where code=?", (r[0],)).fetchone()[0])
    o.append([next((x[k] for k in ks if k in x), 0) / 100 for ks in (("energy", "kcal"), ("fat",), ("carbohydrate", "carbs", "carbohydrates"), ("protein",))])
o = np.array(o, np.float32)
np.save("w/appval.npy", o)
print(o.shape, [(str(A["names"][i]), o[i].round(2).tolist()) for i in (0, 85, 110, 250, 283, 284)])
