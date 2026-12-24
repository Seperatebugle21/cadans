#!/usr/bin/env python3
"""Get the products that people added and an admin approved, for the list inside the next build.

Usage: CADANS_CLOUD_URL=… CADANS_CLOUD_KEY=… fetch_products.py

Writes build/catalog/shared.json for tools/build_catalog.py. A build must not fail because of this:
an app that starts with an older list gets the rest from the server itself. So without the two
variables, without an answer, or on a server that does not know the list yet, it only says so.
"""
import json
import os
import re
import sys
import urllib.request
from pathlib import Path

from check_server import base

OUT = Path(__file__).resolve().parent.parent / "build/catalog/shared.json"
FIELDS = ("code", "name", "brand", "per100", "serving", "rev")


def fetch(url, key):
    found, after = {}, 0
    while True:
        request = urllib.request.Request(
            f"{base(url)}/rest/v1/rpc/products_since", json.dumps({"after": after}).encode(),
            {"apikey": key, "content-type": "application/json", "user-agent": "Cadans build"},
        )
        with urllib.request.urlopen(request, timeout=30) as answer:
            page = json.load(answer)
        for product in page:
            assert re.fullmatch(r"\d{8,14}", product["code"]) and product["rev"] > after, product["code"]
            after = product["rev"]
            found.pop(product["code"], None)
            if not product.get("gone"):
                found[product["code"]] = {field: product[field] for field in FIELDS if field in product}
        if len(page) < 500:
            return list(found.values())


def main():
    url, key = os.environ.get("CADANS_CLOUD_URL"), os.environ.get("CADANS_CLOUD_KEY")
    if not url or not key:
        print("No server set, so no products from people")
        return
    try:
        products = fetch(url, key)
    except (OSError, ValueError, AssertionError, KeyError, TypeError) as problem:
        print(f"::warning::The list of added products is not in this build: {problem}", file=sys.stderr)
        return
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(products, ensure_ascii=False), encoding="utf-8")
    print(f"{len(products)} products from people")


if __name__ == "__main__":
    main()
