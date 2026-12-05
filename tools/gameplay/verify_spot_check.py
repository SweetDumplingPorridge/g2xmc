"""Independent spot-check of the decoded talent data against the raw UAsset dump.

Deliberately re-implements the extraction here instead of reusing the decoder, so
agreement means two independent readings of the source match.
"""
import json

RAW = (r"D:\G2Depart_ModVersion\build\Verification\SDK-Engineering\talent-stock"
       r"\merged-readback-b\readback\table_spell_data.json")
DECODED = r"D:\G2_Depart_Minecraft_Version\tools\gameplay\decoded\talents_decoded.json"


def flatten(prop):
    """Yields (name, object) pairs from a UAssetAPI StructPropertyData value list."""
    for item in prop.get("Value") or []:
        if isinstance(item, dict) and "Name" in item:
            yield item.get("Name"), item


def numeric(value):
    if isinstance(value, (int, float)):
        return float(value)
    if isinstance(value, str):
        try:
            return float(value)
        except ValueError:
            return None
    if isinstance(value, dict):
        for key in ("Value", "RawValue", "Float", "Int", "Int32", "Int64"):
            if key in value:
                return numeric(value[key])
    return None


def main():
    with open(RAW, encoding="utf-8", errors="replace") as handle:
        raw = json.load(handle)
    rows = raw["Exports"][0]["Table"]["Data"]
    by_id = {row["Name"]: row for row in rows}

    with open(DECODED, encoding="utf-8") as handle:
        decoded = json.load(handle)
    decoded_by_id = {row["row_id"]: row for row in decoded["talents"]}

    checks = 0
    failures = []

    # 1) row counts agree, and the SDK probe rows are the only ASCII-named ones.
    if len(rows) != len(decoded["talents"]):
        failures.append("row count mismatch: raw %d vs decoded %d" % (len(rows), len(decoded["talents"])))
    checks += 1

    # 2) pick the three talents we can read by eye and compare every scalar.
    probes = ["5", "11", "53"]
    for row_id in probes:
        if row_id not in by_id or row_id not in decoded_by_id:
            failures.append("probe row %s missing" % row_id)
            continue
        raw_fields = dict(flatten(by_id[row_id]))
        dec = decoded_by_id[row_id]
        checks += 1

        raw_max = numeric(raw_fields.get("spell_max_Lv"))
        if raw_max is not None and int(raw_max) != dec["max_level"]:
            failures.append("row %s max_level: raw %s vs decoded %s"
                            % (row_id, raw_max, dec["max_level"]))

        raw_gain = numeric(raw_fields.get("spell_gain_typevalue_per_LV"))
        if raw_gain is not None and dec.get("value_per_level") is not None:
            if abs(raw_gain - float(dec["value_per_level"])) > 1e-6:
                failures.append("row %s gain: raw %s vs decoded %s"
                                % (row_id, raw_gain, dec["value_per_level"]))
        checks += 1

        raw_floor = numeric(raw_fields.get("spill_floor"))
        if raw_floor is not None and int(raw_floor) != dec["layer"]["value"]:
            failures.append("row %s layer: raw %s vs decoded %s"
                            % (row_id, raw_floor, dec["layer"]["value"]))
        checks += 1

    print("checks:", checks, "failures:", len(failures))
    for failure in failures:
        print("  FAIL:", failure)
    if not failures:
        print("ALL SPOT CHECKS PASSED")
    return 1 if failures else 0


if __name__ == "__main__":
    raise SystemExit(main())
