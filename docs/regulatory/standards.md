# Standards and regulations map
 
Status as researched in November 2026. "Where" points to the place in this
repository that responds to the requirement; process items that a company
QMS would own (e.g. supplier control, post-market surveillance) are not
covered here.

| Standard or regulation | Status | Where |
|---|---|---|
| EU MDR 2017/745, Rule 11 and Annex I GSPR 17 (software) | in force | [intended-use.md](intended-use.md) |
| MDCG 2019-11, software qualification and classification | guidance | [intended-use.md](intended-use.md) |
| EU AI Act (EU) 2024/1689 | in force; Regulation (EU) 2026/1744 (in force 27 Jul 2026) moved high-risk obligations to 2 Dec 2027 (Annex III) and 2 Aug 2028 (Annex I, e.g. medical devices) | [intended-use.md](intended-use.md), [../ai/](../ai/) |
| IEC 62304:2006+A1:2015, software life cycle | in force; edition 2 at FDIS since May 2026 (process rigour levels instead of classes A/B/C, AI development activities), publication expected 2027 | requirements, trace, SOUP decision in [../architecture.md](../architecture.md) |
| ISO 14971:2019, ISO/TR 24971:2020, risk management | in force | [risk-management.md](risk-management.md) |
| AAMI/BSI 34971, ISO 14971 for machine learning | guidance | AI hazards in [risk-management.md](risk-management.md) |
| IEC 60601-1-8, alarm systems | in force | alarm priorities, technical vs physiological alarm conditions (A, B) |
| IEC 62366-1, usability | in force | alarm fatigue as a use-related risk; no usability study done |
| IEC 81001-5-1, health software security | in force | SBOM, no third-party runtime code, model integrity |
| IEC 82304-1, health software products | in force | relevant if an app ships as standalone software |
| ISO 80601-2-61, pulse oximeters | in force | the host device of App A, not this software |
| HL7 FHIR R4, LOINC, UCUM | - | `fhir/VitalSignObservation` |
| FDA 21 CFR 868.2375 / 868.2377 | in force | [intended-use.md](intended-use.md) |
| FDA PCCP guidance for AI-enabled device software functions | final (Dec 2024) | [../ai/change-control-plan.md](../ai/change-control-plan.md) |
| FDA AI-enabled device software functions, lifecycle and submissions | draft (Jan 2025) | model cards, data management |
| FD&C Act section 524B, cyber devices (SBOM) | in force | [../sbom.cdx.json](../sbom.cdx.json) |
