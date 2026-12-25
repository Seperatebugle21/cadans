"""Which classes of Open Images (labels for a whole picture) go with which food of the app. python dish_classes.py -> dish/classes.json"""

import os

CADANS = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import csv, re, json

C = {r[1]: r[0] for r in csv.reader(open("oi_all_classes.csv")) if len(r) == 2}
L = {k.lower(): k for k in C}
rows = [l.rstrip("\n").split("\t") for l in open(CADANS + "/data/plate.tsv") if l.strip() and not l.startswith("#")]
norm = lambda s: re.sub(r"[^a-z ]", "", s.lower().replace("-", " ")).strip()
N = {norm(k): k for k in C}


def forms(w):
    w = norm(w)
    o = [w]
    if w.endswith("ies"):
        o.append(w[:-3] + "y")
    if w.endswith("es"):
        o.append(w[:-2])
    if w.endswith("s"):
        o.append(w[:-1])
    return o + [w + "s"] + [w.replace(x, "").strip() for x in ("fried ", "grilled ", "roasted ", "boiled ", "cooked ")]


BAD = {"Chip", "Wrap", "Egg", "Rice", "Crisp", "Chicken 65", "Hachis parmentier", "Rocket", "Peas", "Artichoke Hearts", "Pulled pork", "Goulash"}
M = {}
for r in rows:
    for n in [r[0].split(",")[0].split("(")[0]] + r[4].split(";"):
        for x in forms(n):
            if x in N and N[x] not in BAD:
                M.setdefault(N[x], []).append(r[0]) if r[0] not in M.get(N[x], []) else None
extra = {
    "Orange (fruit)": "Orange",
    "Mandarin orange": "Mandarin",
    "Tangerine": "Mandarin",
    "Clementine": "Mandarin",
    "Nectarine (Fruit)": "Nectarine",
    "Lemon (plant)": "Lemon",
    "Persian lime": "Lime",
    "Plum (Fruit)": "Plum",
    "Leaf vegetable": "Mixed salad leaves",
    "Scallion": "Spring onion",
    "Bell pepper": "Red pepper",
    "Endive": "Belgian endive (witloof)",
    "Choy sum": "Pak choi",
    "Sweet corn": "Sweetcorn",
    "Stir frying": "Stir-fried vegetables",
    "Fried sweet potato": "Sweet potato fries",
    "Bolognese sauce": "Spaghetti bolognese",
    "Bolognese": "Spaghetti bolognese",
    "Spaghetti": "Spaghetti bolognese;Pasta with tomato sauce",
    "Pasta pomodoro": "Pasta with tomato sauce",
    "Carbonara": "Spaghetti carbonara",
    "Pizza": "Pizza margherita;Pizza with salami;Pizza with vegetables",
    "Hot dog": "Hot dog in a bun",
    "Nachos": "Nachos with cheese",
    "Fajita": "Chicken fajita",
    "Doner kebab": "Döner kebab in bread",
    "Gyro": "Döner kebab in bread",
    "Shawarma": "Döner or kebab meat",
    "Kebab": "Chicken skewer",
    "Club sandwich": "Club sandwich",
    "Pita": "Pita bread",
    "Pretzel": "Soft pretzel",
    "Ground meat": "Minced beef, fried",
    "Beef stroganoff": "Beef in gravy",
    "Beef bourguignon": "Flemish beef stew",
    "Coq au vin": "",
    "Schnitzel": "Breaded schnitzel",
    "Cordon bleu": "Breaded schnitzel",
    "Milanesa": "Breaded schnitzel",
    "Lamb and mutton": "Lamb chop, fried",
    "Duck meat": "Duck breast, fried",
    "Peking duck": "Duck breast, fried",
    "Teriyaki": "Chicken teriyaki",
    "Mongolian beef": "Beef with broccoli",
    "Fish and chips": "Battered cod;Chips (fries)",
    "Fish fry": "Battered cod",
    "Squid (Food)": "Fried squid rings",
    "Sushi": "Sushi roll with salmon;Salmon nigiri",
    "Baked beans": "Beans in tomato sauce",
    "Gouda cheese": "Gouda",
    "Caprese salad": "Tomato and mozzarella salad",
    "Garden salad": "Mixed salad",
    "Salad": "",
    "Poke": "Poké bowl with salmon",
    "Chicken soup": "Chicken noodle soup",
    "Noodle soup": "Chicken noodle soup",
    "Leek soup": "Cream of vegetable soup",
    "Cream of mushroom soup": "Cream of vegetable soup",
    "Porridge": "Oat porridge",
    "Oatmeal": "Oat porridge",
    "Tart": "Fruit tart",
    "Custard tart": "",
    "Lemon tart": "",
    "Chocolate brownie": "Brownie",
    "Mousse": "Chocolate mousse",
    "Chocolate pudding": "Chocolate mousse",
    "Chocolate bar": "Milk chocolate",
    "Crêpe": "Pancake",
    "Stamppot": "Carrot mash (stoemp)",
    "Steak frites": "Steak, fried;Chips (fries)",
    "Penne": "Pasta, cooked",
    "Macaroni": "Pasta, cooked",
    "Fried noodles": "Stir-fried noodles",
    "Curry": "Chicken curry",
    "Rice and curry": "Chicken curry;White rice, cooked",
    "Green curry": "Chicken curry",
    "Butter chicken": "Chicken curry",
    "Korma": "Chicken curry",
    "Stew": "Beef stew with vegetables",
    "Irish stew": "Beef stew with vegetables",
    "Beef tenderloin": "Steak, fried",
    "Rib eye steak": "Steak, fried",
    "Sirloin steak": "Steak, fried",
    "Tartiflette": "Gratin dauphinois",
    "Potato pancake": "Rösti",
    "Currywurst": "Pork sausage, fried",
    "Sausage": "Pork sausage, fried",
    "Frikadeller": "",
    "Croquette": "Potato croquettes",
    "Pilaf": "Fried rice",
    "Biryani": "Fried rice",
    "Black pudding": "Black pudding",
    "Spare ribs": "Spare ribs",
    "Ribs": "Spare ribs",
    "Pork ribs": "Spare ribs",
    "Roast chicken": "Chicken thigh, cooked",
    "Fried chicken": "Crispy chicken strips",
    "Karaage": "Crispy chicken strips",
    "Hendl": "Chicken thigh, cooked",
    "Barbecue chicken": "Chicken drumstick, grilled",
    "Drunken noodles": "Stir-fried noodles",
    "Lo mein": "Stir-fried noodles",
    "Yakisoba": "Stir-fried noodles",
    "Laksa": "",
    "Bibimbap": "",
    "Tapas": "",
    "Full breakfast": "Fried egg;Bacon, fried",
    "Fried egg": "Fried egg",
    "Naan": "",
    "Empanada": "",
    "Enchilada": "",
    "Raclette": "",
    "Poutine": "",
    "Clam chowder": "",
    "Meat": "",
    "Fish": "",
    "Vegetable": "",
    "Soup": "",
    "Stuffing": "",
    "Antipasto": "",
    "Calamari": "",
    "Ice cream": "",
    "Fried rice": "Fried rice",
    "Seafood": "",
    "Gelato": "",
    "Blackberry (Plant)": "",
    "Olive": "Black olives;Green olives",
    "Crab cake": "",
    "Congee": "",
    "Hot pot": "",
    "Tom yum": "",
    "Gumbo": "",
    "Cassoulet": "",
    "Pierogi": "",
    "Kimchi": "",
    "Cobb salad": "",
    "Seaweed salad": "",
    "Onigiri": "",
    "Tempura": "Fried prawns",
    "Tonkatsu": "Breaded schnitzel",
    "Kung pao chicken": "Sweet and sour chicken",
    "General tso's chicken": "Sweet and sour chicken",
    "Orange chicken": "Sweet and sour chicken",
    "Egg salad": "",
    "Chicken salad": "",
    "Cauliflower cheese": "Cauliflower, cooked",
    "Meatball": "Meatballs in tomato sauce",
    "Pad thai": "Pad thai",
}
for k, v in extra.items():
    if k not in C:
        print("not there", k)
        continue
    M[k] = [x for x in v.split(";") if x]
names = {r[0] for r in rows}
for k, v in M.items():
    for x in v:
        assert x in names, (k, x)
covered = {x for v in M.values() for x in v}
print(len(M), "classes", len(covered), "foods of", len(rows))
print("no pictures:", " ; ".join(sorted(names - covered)))
json.dump({k: {"id": C[k], "foods": v} for k, v in M.items()}, open("dish/classes.json", "w"), indent=0, ensure_ascii=False)
