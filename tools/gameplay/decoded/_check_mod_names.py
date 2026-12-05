import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
cand = os.path.join(REPO, "src", "main", "resources", "data", "g2xmc", "gameplay", "talents.json")
print("mod talents.json exists:", os.path.exists(cand), cand)

d = json.load(open(os.path.join(HERE, "talents_decoded.json"), encoding="utf-8"))
table = {int(t["row_id"]): t for t in d["talents"]}
S = d["summary"]
print("max_level values:", sorted({t["max_level"] for t in d["talents"]}))
print("cost_per_level values:", S["cost_per_level_values"])
print("rows_max_level_3:", S["rows_max_level_3"])

if os.path.exists(cand):
    mod = json.load(open(cand, encoding="utf-8"))
    nodes = mod.get("talents") or []
    print("mod nodes:", len(nodes), "| effects non-null:",
          sum(1 for n in nodes if n.get("effect") is not None))
    diff = []
    for n in nodes:
        num = n["number"]
        t = table.get(num)
        if not t:
            diff.append((num, n["name"], "<missing row>"))
        elif t["display"]["name"] != n["name"]:
            diff.append((num, n["name"], t["display"]["name"]))
    print("name mismatches:", len(diff))
    for x in diff:
        print("   #%s mod=%r table=%r" % x)
    # category/layer agreement
    bad = [(n["number"], n["category"], table[n["number"]]["class"]["category"], n["layer"],
            table[n["number"]]["layer"]["value"])
           for n in nodes if table.get(n["number"]) and
           (n["category"] != table[n["number"]]["class"]["category"]
            or n["layer"] != table[n["number"]]["layer"]["value"])]
    print("category/layer mismatches:", len(bad), bad[:10])
