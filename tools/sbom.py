"""Writes docs/sbom.cdx.json, a CycloneDX 1.5 SBOM, from the pinned versions
in python/requirements.txt and tools/fetch_jacoco.sh. The Java product has
no third-party runtime components; everything listed besides the Java
platform is build, test or offline tooling (scope "excluded")."""

from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def main() -> None:
    comps = [{"type": "platform", "name": "Java SE", "version": "21", "scope": "required",
              "description": "runtime; any conformant Java 21 runtime, no third-party libraries"}]
    jac = (ROOT / "tools/fetch_jacoco.sh").read_text()
    ver = re.search(r"^VER=(\S+)$", jac, re.M).group(1)
    sha = re.search(r"^SHA=(\S+)$", jac, re.M).group(1)
    comps.append({"type": "library", "group": "org.jacoco", "name": "jacoco", "version": ver, "scope": "excluded",
                  "purl": f"pkg:maven/org.jacoco/jacoco@{ver}", "hashes": [{"alg": "SHA-256", "content": sha}],
                  "properties": [{"name": "use", "value": "test-time coverage measurement"}]})
    for line in (ROOT / "python/requirements.txt").read_text().splitlines():
        m = re.match(r"^([A-Za-z0-9_.-]+)==(\S+)$", line.strip())
        if m:
            comps.append({"type": "library", "name": m.group(1), "version": m.group(2), "scope": "excluded",
                          "purl": f"pkg:pypi/{m.group(1).lower()}@{m.group(2)}",
                          "properties": [{"name": "use", "value": "offline: simulation, training, evaluation, tests"}]})
    bom = {"bomFormat": "CycloneDX", "specVersion": "1.5", "version": 1,
           "metadata": {"component": {"type": "application", "name": "medtech-spectral-platform",
                                      "description": "Java runtime of the spectral platform"}},
           "components": comps}
    (ROOT / "docs/sbom.cdx.json").write_text(json.dumps(bom, indent=1) + "\n")
    print(f"sbom: {len(comps)} components, {sum(c['scope'] == 'required' for c in comps)} in the runtime")


if __name__ == "__main__":
    main()
