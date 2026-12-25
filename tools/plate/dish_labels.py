"""Labels that Google's own model gave to the training pictures, kept when it was sure and when they are of our dishes."""

import json, subprocess

B = {v["id"].encode() for v in json.load(open("dish/classes.json")).values()}
p = subprocess.Popen(
    ["curl", "-sS", "--retry", "3", "https://storage.googleapis.com/openimages/v7/oidv7-train-annotations-machine-imagelabels.csv"],
    stdout=subprocess.PIPE,
    bufsize=1 << 20,
)
n = t = 0
with open("dish/mach.csv", "wb") as o:
    for l in p.stdout:
        t += 1
        a = l.split(b",")
        if a[2] in B and float(a[3]) >= 0.6:
            o.write(a[0] + b"," + a[2] + b"," + a[3])
            n += 1
        if t % 20000000 == 0:
            print(t, n, flush=True)
print("ready", t, n, p.wait())
