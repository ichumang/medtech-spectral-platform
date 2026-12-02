"""Summarise a JaCoCo CSV report: line and branch coverage per package and total."""
import csv
import json 
import sys
from collections import defaultdict

rows = list(csv.DictReader(open(sys.argv[1])))
pkg = defaultdict(lambda: [0, 0, 0, 0])
for r in rows:
    p = pkg[r["PACKAGE"]]
    p[0] += int(r["LINE_COVERED"]); p[1] += int(r["LINE_MISSED"])
    p[2] += int(r["BRANCH_COVERED"]); p[3] += int(r["BRANCH_MISSED"])
def pct(c, m):
    return round(100.0 * c / (c + m), 1) if c + m else 100.0
tot = [sum(v[i] for v in pkg.values()) for i in range(4)]
out = {"line_percent": pct(tot[0], tot[1]), "branch_percent": pct(tot[2], tot[3]),
       "packages": {k: {"line_percent": pct(v[0], v[1]), "branch_percent": pct(v[2], v[3])} for k, v in sorted(pkg.items())}}
json.dump(out, open(sys.argv[2], "w"), indent=1)
print(f"java coverage: lines {out['line_percent']} %, branches {out['branch_percent']} %")
