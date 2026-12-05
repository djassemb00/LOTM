#!/usr/bin/env python3
"""Source heuristic baseline, NOT an exhaustive feature inventory or Kotlin parser."""
import argparse
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN = "app/src/main/java/com/lotm/spaceodyssey/MainActivity.kt"
DIALOGS = "app/src/main/java/com/lotm/spaceodyssey/ui/OverlayDialogs.kt"
OUTPUT = ROOT / "release_surface_inventory.json"


def inventory(root=ROOT):
    main = (root / MAIN).read_text()
    dialogs = (root / DIALOGS).read_text()
    entries = []
    # These particular callbacks are parameterless and each begins at class indentation.
    callbacks = list(re.finditer(r"^    override fun (on\w+Clicked)\(\) \{", main, re.M))
    for match in callbacks:
        rest = main[match.end():]
        end = re.search(r"^    }", rest, re.M)
        body = rest[:end.start()] if end else rest
        entries.append({"callback": match[1], "source": MAIN,
                        "dialogs": sorted(set(re.findall(r"OverlayDialogs\.(show\w+)\(", body))),
                        "acceptance": "unreviewed"})
    declarations = []
    for match in re.finditer(r"^    (?:(private|internal|public) )?fun (show\w+)\(", dialogs, re.M):
        declarations.append({"function": match[2], "visibility": match[1] or "public",
                             "source": DIALOGS, "acceptance": "unreviewed"})
    return {"schema": 1, "kind": "source-heuristic-not-feature-completeness",
            "scope": {"channel": "limited-apk-test", "audience": "general-not-child-directed",
                      "feature_target": "all-visible-features-supported"},
            "activity_entries": entries, "dialog_declarations": declarations,
            "limitations": ["Does not enumerate controls inside dialogs, dynamic tabs, HUD hit targets or engine commands.",
                            "Declarations and callbacks are not proof of visibility, reachability or support.",
                            "Acceptance is deliberately unreviewed; manual matrix and runtime evidence are required."]}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    text = json.dumps(inventory(), ensure_ascii=False, indent=2) + "\n"
    if args.check:
        if not OUTPUT.exists() or OUTPUT.read_text() != text:
            raise SystemExit("Release surface baseline drift: regenerate and review acceptance scope")
        print("Release surface heuristic baseline matches source; NOT feature acceptance.")
    else:
        OUTPUT.write_text(text)


if __name__ == "__main__":
    main()
