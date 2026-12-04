#!/usr/bin/env python3
"""
Source-level heuristic checks for Space Odyssey 3D (Android Kotlin + OpenGL ES 3.0).
Checks file/resource presence, XML parsing, selected source structure, shader declarations
and selected numeric/mesh invariants. Kotlin token/regex scans are not a Kotlin parser or
compiler: they do not resolve types, overloads, all symbols, resource merging or bytecode.
Passing is not build correctness, test execution, rendered output or release approval.
Use Gradle compilation/JVM tests and separate device tests for those boundaries.
"""

import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
APP = os.path.join(ROOT, "app")
SRC_MAIN = os.path.join(APP, "src", "main")
JAVA_ROOT = os.path.join(SRC_MAIN, "java", "com", "lotm", "spaceodyssey")
RES_ROOT = os.path.join(SRC_MAIN, "res")

errors = []
warnings = []


def check_file_exists(rel_path):
    p = os.path.join(ROOT, rel_path)
    if not os.path.isfile(p):
        errors.append(f"Missing required file: {rel_path}")
        return False
    return True


def check_xml_files():
    manifest = os.path.join(SRC_MAIN, "AndroidManifest.xml")
    if not os.path.isfile(manifest):
        errors.append("Missing AndroidManifest.xml")
        return
    try:
        tree = ET.parse(manifest)
        mroot = tree.getroot()
        app_el = mroot.find("application")
        if app_el is None:
            errors.append("Manifest missing <application>")
        else:
            ns = "{http://schemas.android.com/apk/res/android}"
            for attr in ["icon", "roundIcon", "label", "theme"]:
                val = app_el.attrib.get(ns + attr, "")
                if val.startswith("@mipmap/"):
                    name = val.split("/", 1)[1]
                    if not os.path.isfile(os.path.join(RES_ROOT, "mipmap-anydpi-v26", f"{name}.xml")):
                        errors.append(f"Manifest references missing mipmap {val}")
                elif val.startswith("@string/"):
                    name = val.split("/", 1)[1]
                    strings_xml = os.path.join(RES_ROOT, "values", "strings.xml")
                    st = ET.parse(strings_xml).getroot()
                    if not any(el.attrib.get("name") == name for el in st.findall("string")):
                        errors.append(f"Manifest references missing string {val}")
                elif val.startswith("@style/"):
                    name = val.split("/", 1)[1]
                    themes_xml = os.path.join(RES_ROOT, "values", "themes.xml")
                    tt = ET.parse(themes_xml).getroot()
                    if not any(el.attrib.get("name") == name for el in tt.findall("style")):
                        errors.append(f"Manifest references missing style {val}")
    except Exception as e:
        errors.append(f"Manifest XML parse error: {e}")

    # Validate all XML files in res/
    for dirpath, _, filenames in os.walk(RES_ROOT):
        for fn in filenames:
            if fn.endswith(".xml"):
                fp = os.path.join(dirpath, fn)
                try:
                    ET.parse(fp)
                except Exception as e:
                    errors.append(f"Invalid XML {fp}: {e}")


def check_balanced_delimiters(text, filepath):
    stack = []
    pairs = {"{": "}", "(": ")", "[": "]"}
    closing = {v: k for k, v in pairs.items()}
    in_line_comment = False
    in_block_comment = False
    in_str = False
    in_triple_str = False
    i = 0
    n = len(text)
    line = 1
    while i < n:
        ch = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if ch == "\n":
            line += 1
            in_line_comment = False
            i += 1
            continue
        if in_line_comment:
            i += 1
            continue
        if in_block_comment:
            if ch == "*" and nxt == "/":
                in_block_comment = False
                i += 2
                continue
            i += 1
            continue
        if in_triple_str:
            if text[i : i + 3] == '"""':
                in_triple_str = False
                i += 3
                continue
            i += 1
            continue
        if in_str:
            if ch == "\\":
                i += 2
                continue
            if ch == '"':
                in_str = False
            i += 1
            continue
        # Start comments or strings
        if ch == "/" and nxt == "/":
            in_line_comment = True
            i += 2
            continue
        if ch == "/" and nxt == "*":
            in_block_comment = True
            i += 2
            continue
        if text[i : i + 3] == '"""':
            in_triple_str = True
            i += 3
            continue
        if ch == '"':
            in_str = True
            i += 1
            continue
        if ch == "'":
            # skip char literal: e.g. 'a' (3 chars) or '\n' (4 chars) or '\u000C' (8 chars)
            if nxt == "\\" and i + 2 < n and text[i + 2] == "u":
                i += 8
            elif nxt == "\\":
                i += 4
            else:
                i += 3
            continue

        if ch in pairs:
            stack.append((ch, line))
        elif ch in closing:
            if not stack or stack[-1][0] != closing[ch]:
                errors.append(f"Unbalanced delimiter '{ch}' at {filepath}:{line}")
                return
            stack.pop()
        i += 1

    if stack:
        ch, ln = stack[-1]
        errors.append(f"Unclosed delimiter '{ch}' opened at {filepath}:{ln}")


def check_kotlin_files():
    kt_files = []
    for base in [JAVA_ROOT, os.path.join(APP, "src", "test")]:
        for dirpath, _, filenames in os.walk(base):
            for fn in filenames:
                if fn.endswith(".kt"):
                    kt_files.append(os.path.join(dirpath, fn))

    if len(kt_files) < 12:
        errors.append(f"Expected >= 12 Kotlin files, found {len(kt_files)}")

    for fp in kt_files:
        with open(fp, "r", encoding="utf-8") as f:
            content = f.read()
        check_balanced_delimiters(content, fp)
        if not re.search(r"^\s*package\s+com\.lotm\.spaceodyssey", content, re.MULTILINE):
            errors.append(f"Missing/invalid package declaration in {fp}")

    return kt_files



def check_top_level_membership(kt_files):
    """
    Guard against the mistake that broke CI once: a helper appended to the end of a
    large class after the closing brace, which Kotlin reports as a dozen unrelated
    "unresolved reference" errors instead of pointing at the real problem.

    Every Kotlin file here declares exactly one top-level class/object/enum. So the
    depth of any line that starts with four spaces and a member keyword must be
    exactly 1 (inside that one declaration).
    """
    import re

    member_re = re.compile(r"^    ((private|internal|public|protected|override|suspend|inline|open|abstract|final)\s+)*(fun|val|var|class|object|companion)\b")
    for path in kt_files:
        with open(path, "r", encoding="utf-8") as fh:
            depth = 0
            paren = 0
            for linenum, raw in enumerate(fh, start=1):
                code = raw.split("//")[0]
                code = re.sub(r'"(?:\\.|[^"\\])*"', '""', code)
                if depth == 0 and paren == 0 and linenum > 5 and member_re.match(raw):
                    errors.append(
                        f"Member declared outside its class at {path}:{linenum} — "
                        "a helper was appended after the closing brace"
                    )
                    break
                for ch in code:
                    if ch == "{":
                        depth += 1
                    elif ch == "}":
                        depth -= 1
                    elif ch in "([":
                        paren += 1
                    elif ch in ")]":
                        paren -= 1

def check_glsl_shaders():
    shader_kt = os.path.join(JAVA_ROOT, "engine", "ShaderProgram.kt")
    renderer_kt = os.path.join(JAVA_ROOT, "engine", "SpaceRenderer.kt")
    model_gpu_kt = os.path.join(JAVA_ROOT, "engine", "ModelGpuMesh.kt")
    with open(shader_kt, "r", encoding="utf-8") as f:
        shader_src = f.read()
    with open(renderer_kt, "r", encoding="utf-8") as f:
        renderer_src = f.read()
    if os.path.isfile(model_gpu_kt):
        with open(model_gpu_kt, "r", encoding="utf-8") as f:
            renderer_src += "\n" + f.read()

    # Extract all triple-quoted GLSL shader blocks
    blocks = re.findall(r'val\s+(\w+_(?:VS|FS))\s*=\s*"""(.*?)"""', shader_src, re.DOTALL)
    # 5 authored VS/FS pairs plus the §3 degraded-mode fallback pair (#275).
    if len(blocks) != 12:
        errors.append(f"Expected 12 shader blocks (6 VS + 6 FS), found {len(blocks)}")

    declared_uniforms = set()
    for name, raw_body in blocks:
        # Simulate Kotlin trimIndent()
        lines = raw_body.splitlines()
        while lines and not lines[0].strip():
            lines.pop(0)
        while lines and not lines[-1].strip():
            lines.pop()
        non_empty = [ln for ln in lines if ln.strip()]
        min_indent = min(len(ln) - len(ln.lstrip()) for ln in non_empty)
        cleaned = "\n".join(ln[min_indent:] if len(ln) >= min_indent else "" for ln in lines)

        if not cleaned.startswith("#version 300 es"):
            errors.append(f"Shader {name} does not start with '#version 300 es'")
        if name.endswith("_FS") and "precision highp float;" not in cleaned:
            errors.append(f"Fragment shader {name} missing precision qualifier")
        check_balanced_delimiters(cleaned, f"Shader:{name}")

        for m in re.finditer(r"uniform\s+\w+\s+(\w+)\s*(?:\[\s*\d+\s*\])?\s*;", cleaned):
            declared_uniforms.add(m.group(1))

    # Verify every uniform set in SpaceRenderer exists in shaders
    used_uniforms = set(
        re.sub(r"\[.*?\]", "", name)
        for name in re.findall(r'\.set(?:Mat4|Vec3|Vec4|Float|Int)\(\s*"([^"]+)"', renderer_src)
    )
    missing = used_uniforms - declared_uniforms
    if missing:
        errors.append(f"Renderer sets undeclared uniforms: {sorted(missing)}")


def main():
    required = [
        "build.gradle.kts",
        "settings.gradle.kts",
        "gradle.properties",
        "gradle/wrapper/gradle-wrapper.properties",
        "app/build.gradle.kts",
        "app/proguard-rules.pro",
        "app/src/main/AndroidManifest.xml",
        "app/src/main/res/drawable/ic_launcher_background.xml",
        "app/src/main/res/drawable/ic_launcher_foreground.xml",
        "app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml",
        "app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml",
        "app/src/main/res/values/colors.xml",
        "app/src/main/res/values/strings.xml",
        "app/src/main/res/values/themes.xml",
        "app/src/main/res/values-ar/strings.xml",
        "app/src/main/assets/models/CREDITS.md",
        "app/src/main/assets/models/ship_vanguard.glb",
        "app/src/main/assets/models/ship_racer.glb",
        "app/src/main/assets/models/ship_cargo.glb",
        "app/src/main/assets/models/ship_dispatcher.glb",
        "app/src/main/assets/models/ship_quat_a.glb",
        "app/src/main/assets/models/ship_titan.glb",
        "app/src/main/assets/models/ship_bob.glb",
        "app/src/main/assets/models/ship_challenger.glb",
        "app/src/main/assets/models/ship_phantom.glb",
        "app/src/main/assets/models/ship_omen.glb",
        "app/src/main/assets/models/ship_pancake.glb",
        "app/src/main/assets/models/ship_zenith.glb",
        "app/src/main/assets/models/ship_pirate.glb",
        "app/src/main/assets/models/ship_pirate_scout.glb",
        "app/src/main/assets/models/ship_pirate_raider.glb",
        "app/src/main/assets/models/ship_speeder.glb",
        "app/src/main/assets/models/ship_pirate_miner.glb",
        "app/src/main/assets/models/ship_pirate_boss.glb",
        "app/src/main/assets/models/wingman_drone.glb",
        "app/src/main/assets/models/space_station.glb",
        "app/src/main/assets/models/space_station_mir.glb",
        "app/src/main/assets/models/space_station_skylab.glb",
        "app/src/main/assets/models/space_station_depot.glb",
        "app/src/main/assets/models/space_station_outpost.glb",
        "app/src/main/assets/models/space_station_dome.glb",
        "app/src/main/assets/models/space_station_hangar_lg.glb",
        "app/src/main/assets/models/warp_gate.glb",
        "app/src/main/assets/models/warp_gate_ring.glb",
        "app/src/main/assets/models/derelict_wreck.glb",
        "app/src/main/assets/models/wreck_hubble.glb",
        "app/src/main/assets/models/wreck_shuttle.glb",
        "app/src/main/assets/models/wreck_solarsail.glb",
        "app/src/main/assets/models/wreck_kepler.glb",
        "app/src/main/assets/models/wreck_mer.glb",
        "app/src/main/assets/models/wreck_satellite.glb",
        "app/src/main/assets/models/wreck_lander.glb",
        "app/src/main/assets/models/wreck_cargo.glb",
        "app/src/main/assets/models/asteroid.glb",
        "app/src/main/assets/models/asteroid_eros.glb",
        "app/src/main/assets/models/asteroid_itokawa.glb",
        "app/src/main/assets/models/asteroid_rock.glb",
        "app/src/main/assets/models/asteroid_debris.glb",
        "app/src/main/assets/models/asteroid_natural_f.glb",
        "app/src/main/assets/models/meteoroid_c.glb",
        "app/src/main/assets/models/meteoroid_d.glb",
        "app/src/main/assets/models/crystal_spiked.glb",
        "app/src/main/assets/models/comet_ice_spiky.glb",
        "app/src/main/assets/models/dwarf_molten.glb",
        "app/src/main/assets/models/supernova_cygnus.glb",
        "app/src/main/assets/models/supernova_g292.glb",
        "app/src/main/assets/models/missile.glb",
        "app/src/main/assets/models/missile_heavy.glb",
        "app/src/main/assets/models/loot_crate.glb",
        "app/src/main/assets/models/loot_sphere.glb",
    ]
    for r in required:
        check_file_exists(r)

    check_xml_files()
    kt_files = check_kotlin_files()
    check_top_level_membership(kt_files)
    check_glsl_shaders()

    print(f"Checked {len(kt_files)} Kotlin files, XML manifests/resources, and 12 GLSL ES 3.00 shaders.")
    if warnings:
        print("Warnings:")
        for w in warnings:
            print(f"  [WARN] {w}")
    if errors:
        print("Errors:")
        for e in errors:
            print(f"  [ERR] {e}")
        sys.exit(1)
    print("SOURCE HEURISTIC CHECKS PASSED (not Kotlin type-checking, compilation or device validation).")


if __name__ == "__main__":
    main()
