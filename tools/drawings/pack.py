"""A drawing as a few hundred bytes, for the database that ships with the app. `Drawing.kt` in the shared core reads it.

All numbers are varints and those that can be below zero are zigzagged first:
version, flags (1 goes round, 2 starts again, 4 has a floor, 8 is seen from the side), pace and rest in hundredths of a
second, left, bottom, width, height, how many frames, how many tracks. A track is one point through the whole move: 0 when it
stands still or else 1, then x and y, then how far they go in every next frame. Last the shapes: how many, and for each its
ink, form, width, part and points, as numbers of tracks. Places are counted in steps of 2 millimetres.
"""
VERSION = 1
INKS = ("far", "body", "gap", "gear", "prop")
FORMS = ("line", "dot", "ring", "area")
PARTS = ("", "head", "neck", "torso", "arm", "fore", "thigh", "shin", "foot", "arm2", "fore2", "thigh2", "shin2", "foot2", "hand")
PER_METRE = 500


def varint(out, n):
    assert n >= 0, n
    while n > 127:
        out.append(n & 127 | 128)
        n >>= 7
    out.append(n)


def pack(drawing):
    out = bytearray()
    signed = lambda n: varint(out, 2 * n if n >= 0 else -2 * n - 1)
    step = lambda metres: round(metres * PER_METRE)
    left, bottom, right, top = drawing.bounds()
    varint(out, VERSION)
    varint(out, drawing.loop | drawing.once << 1 | drawing.floor << 2 | drawing.side << 3)
    varint(out, round(drawing.pace * 100))
    varint(out, round(drawing.rest * 100))
    for metres in (left, bottom, right - left, top - bottom):
        signed(step(metres))
    count = len(drawing.frames)
    tracks, shapes = {}, []
    for ink, form, width, part, frames in drawing.shapes:
        if step(width) == 0:
            continue  # Only there to leave room.
        points = []
        for n in range(len(frames[0])):
            track = tuple((step(f[n][0]), step(f[n][1])) for f in frames)
            if all(p == track[0] for p in track):
                track = track[:1]
            points.append(tracks.setdefault(track, len(tracks)))
        shapes.append((INKS.index(ink), FORMS.index(form), step(width), PARTS.index(part), points))
    varint(out, count)
    varint(out, len(tracks))
    for track in tracks:
        assert len(track) in (1, count)
        varint(out, len(track) > 1)
        x = y = 0
        for px, py in track:
            signed(px - x)
            signed(py - y)
            x, y = px, py
    varint(out, len(shapes))
    for ink, form, width, part, points in shapes:
        for n in (ink, form, width, part, len(points), *points):
            varint(out, n)
    return bytes(out)
