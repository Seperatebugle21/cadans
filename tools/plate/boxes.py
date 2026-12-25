"""Keeps the boxes around food and tableware from the training part of Open Images."""

import csv, io, sys, urllib.request, time

names = {r[0]: r[1] for r in csv.reader(open("oi_oidv7-class-descriptions.csv"))}
want = set(open("oi_foods.txt").read().strip().split("\n"))
ids = {k for k, v in names.items() if v in want}
print("missing", want - {names[i] for i in ids})
r = urllib.request.urlopen("https://storage.googleapis.com/openimages/v6/oidv6-train-annotations-bbox.csv")
t = time.time()
n = k = 0
with open("oi/train.csv", "w") as o:
    f = io.TextIOWrapper(io.BufferedReader(r, 1 << 22))
    head = f.readline()
    o.write(head)
    for l in f:
        n += 1
        p = l.split(",", 3)
        if p[2] in ids:
            o.write(l)
            k += 1
print(n, k, round(time.time() - t))
