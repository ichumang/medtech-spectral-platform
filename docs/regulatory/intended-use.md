# Intended use and classification

Draft statements for the three products, written to drive requirements and
risk analysis. Classification is the manufacturer's preliminary reasoning,
not a notified-body or FDA decision. 

## App A: ward respiratory monitor (PPG)

**Intended use.** Software that derives the respiratory rate of adult
patients on general hospital wards from the photoplethysmogram of a
connected pulse oximeter (finger sensor, 125 Hz), shows it every 8 s, raises
a high-priority alarm when the rate stays below the low limit (default
8/min) and a technical alarm when no reliable rate is available for 60 s.
Users: ward nurses. Typical patients: adults after surgery or receiving
opioids.

**Not intended for:** apnea monitoring (a stopped breath gives no rate,
not a zero rate - the technical alarm follows after 60 s); children and
neonates; ventilated patients; use without the host oximeter's own SpO2
and pulse alarms.

**EU MDR:** Rule 11 - software monitoring a vital physiological parameter
whose variations could result in immediate danger: **class IIb**.
**US:** a breathing frequency monitor, 21 CFR 868.2375 (product code BZQ,
class II, 510(k)) is the likely route; predicate search pending.

## App B: neonatal contactless breathing and apnea monitor (60 GHz radar)

**Intended use.** Software for a 60 GHz FMCW radar module above an
incubator or cot that measures the breathing of a neonate without contact,
shows the respiratory rate and raises an apnea alarm when no breathing has
been detected for 15 s; motion or a lost target raise a technical alarm.
Users: neonatal nurses. Environment: neonatal units.

**Not intended for:** home use; heart-rate display (heart rate is computed
for investigation only and is not shown); use as the only monitor of a
neonate at risk without the unit's standard monitoring.

**EU MDR:** Rule 11 as above: **class IIb**. The radar hardware also falls
under the Radio Equipment Directive; out of scope of this software.
**US:** apnea monitor, 21 CFR 868.2377 (class II with special controls,
product code FLS for facility use).

## App C: fistula bruit screening (digital stethoscope)

**Intended use.** Software that analyses 4 s recordings (8 kHz) taken with a
digital stethoscope at three sites over the arteriovenous fistula of a
haemodialysis patient, and recommends referral for imaging when the sound
indicates a stenosis. Results per patient: REFER, NO_REFERRAL or
REPEAT_RECORDING. Users: dialysis nurses before a session. It does not
diagnose; the referral decision stays with the clinician.

**EU MDR:** Rule 11 - information used for decisions with diagnostic
purposes: class IIa, or **IIb** if a missed referral can lead to a serious
deterioration or surgical intervention (thrombosis, loss of the access).
IIb is the working assumption until the rationale per MDCG 2019-11 is done.
**US:** no established product code for fistula bruit analysis was
identified; De Novo versus 510(k) depends on a predicate search.

## Common

- **IEC 62304 software safety class:** C for A and B (alarms whose
  failure can contribute to death or serious injury). For C, B or C
  depending on whether a missed referral can contribute to serious injury
  (loss of the access); C is assumed until the risk analysis decides. Under
  the coming edition, which replaces classes by process rigour levels, the
  higher level applies.
- **EU AI Act:** each product contains a machine-learning component and
  needs a notified body under the MDR, so each is a high-risk AI system
  (Art. 6(1), Annex I). Design responses: data governance and splits
  ([../data.md](../data.md), Art. 10), per-window logging of model outputs
  (Art. 12), information on limits in this documentation (Art. 13), the AI
  can only withhold or inform while deterministic rules raise alarms
  (Art. 14), acceptance criteria fixed before test evaluation (Art. 15).
- **Cybersecurity:** network output is FHIR only; SBOM in
  [../sbom.cdx.json](../sbom.cdx.json); model files verified by SHA-256
  before use.
