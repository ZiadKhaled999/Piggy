#!/usr/bin/env python3
"""Reproducible token extractor for PiggyUI (app/src/main only, excludes forbidden dirs)."""
import json
import os
import re
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
JAVA_DIR = ROOT / "app/src/main/java/com/oryno/piggy_ledger"
RES_DIR = ROOT / "app/src/main/res"
OUT_PATH = Path(__file__).resolve().parents[1] / "tokens_raw_summary.json"

FORBIDDEN_PARTS = {"public/" + "assets/aistudio", "beta " + "images", "Swim." + "png", "search." + "png"}


def rel(path: Path) -> str:
    s = str(path.relative_to(ROOT))
    for bad in FORBIDDEN_PARTS:
        if bad in s:
            raise RuntimeError(f"Forbidden path touched: {s}")
    return s


def top_files(file_counts: dict, limit: int = 3):
    return [
        {"file": f, "count": c}
        for f, c in sorted(file_counts.items(), key=lambda x: (-x[1], x[0]))[:limit]
    ]


def add_hit(counter: Counter, file_map: dict, key: str, rpath: str):
    counter[key] += 1
    file_map[key][rpath] += 1


def main():
    kt_files = sorted(JAVA_DIR.rglob("*.kt"))
    ui_kt_files = [p for p in kt_files if "/ui/" in str(p) or p.name == "MainActivity.kt"]

    hex_counts = Counter()
    hex_files = defaultdict(Counter)
    hex_outside_theme = Counter()
    hex_outside_files = defaultdict(Counter)

    named_color_counts = Counter()
    named_color_files = defaultdict(Counter)

    dp_padding = Counter()
    dp_padding_files = defaultdict(Counter)
    dp_spaced = Counter()
    dp_spaced_files = defaultdict(Counter)
    dp_all = Counter()
    dp_all_files = defaultdict(Counter)

    radii_counts = Counter()
    radii_files = defaultdict(Counter)

    font_size_counts = Counter()
    font_size_files = defaultdict(Counter)
    font_weight_counts = Counter()
    font_weight_files = defaultdict(Counter)
    font_family_counts = Counter()
    font_family_files = defaultdict(Counter)

    elevation_counts = Counter()
    elevation_files = defaultdict(Counter)
    border_counts = Counter()
    border_files = defaultdict(Counter)

    anim_api_counts = Counter()
    anim_api_files = defaultdict(Counter)
    tween_dur_counts = Counter()
    tween_dur_files = defaultdict(Counter)
    easing_counts = Counter()
    easing_files = defaultdict(Counter)
    spring_counts = Counter()
    spring_files = defaultdict(Counter)

    # Regex patterns
    re_color_hex = re.compile(r"Color\((0x[0-9A-Fa-f]{6,8})\)")
    re_color_named = re.compile(r"\bColor\.(White|Black|Transparent|Red|Green|Gray|DarkGray|LightGray|Blue|Cyan|Magenta|Yellow)\b")
    re_dp = re.compile(r"\b(\d+(?:\.\d+)?)\.dp\b")
    re_pad_dp = re.compile(r"\.padding\(([^)]+)\)")
    re_spaced_dp = re.compile(r"spacedBy\(\s*(\d+(?:\.\d+)?)\.dp")
    re_rounded = re.compile(r"RoundedCornerShape\(([^)]+)\)")
    re_circle = re.compile(r"\bCircleShape\b")
    re_font_size = re.compile(r"fontSize\s*=\s*(\d+(?:\.\d+)?)\.sp")
    re_font_weight = re.compile(r"FontWeight\.([A-Za-z0-9_]+)")
    re_font_family = re.compile(r"FontFamily\.([A-Za-z0-9_]+)|R\.font\.([A-Za-z0-9_]+)")
    re_elev = re.compile(r"(?:defaultElevation|elevation)\s*=\s*(\d+(?:\.\d+)?)\.dp")
    re_shadow = re.compile(r"\.shadow\([^)]*?(\d+(?:\.\d+)?)\.dp")
    re_border = re.compile(r"(?:BorderStroke|\.border)\([^)]*?(\d+(?:\.\d+)?)\.dp")
    re_anim_api = re.compile(
        r"\b(animateFloatAsState|animateDpAsState|animateColorAsState|animateIntAsState|"
        r"AnimatedVisibility|AnimatedContent|Crossfade|rememberInfiniteTransition|"
        r"Animatable|tween|spring|keyframes|infiniteRepeatable|graphicsLayer|"
        r"LottieAnimation|rememberLottieComposition|animateItem)\b"
    )
    re_tween = re.compile(r"tween\(([^)]*)\)")
    re_spring = re.compile(r"spring(?:<[^>]+>)?\(([^)]*)\)")
    re_easing = re.compile(r"\b(FastOutSlowInEasing|LinearEasing|LinearOutSlowInEasing|FastOutLinearInEasing|CubicBezierEasing\([^)]+\))")

    for p in kt_files:
        rp = rel(p)
        is_theme = "/ui/theme/" in str(p)
        text = p.read_text(encoding="utf-8", errors="ignore")

        for m in re_color_hex.finditer(text):
            val = m.group(1).upper().replace("0X", "0x")
            add_hit(hex_counts, hex_files, val, rp)
            if not is_theme:
                add_hit(hex_outside_theme, hex_outside_files, val, rp)

        for m in re_color_named.finditer(text):
            add_hit(named_color_counts, named_color_files, f"Color.{m.group(1)}", rp)

        if p in ui_kt_files:
            for m in re_dp.finditer(text):
                add_hit(dp_all, dp_all_files, f"{m.group(1)}.dp", rp)

            for m in re_pad_dp.finditer(text):
                for dm in re_dp.finditer(m.group(1)):
                    add_hit(dp_padding, dp_padding_files, f"{dm.group(1)}.dp", rp)

            for m in re_spaced_dp.finditer(text):
                add_hit(dp_spaced, dp_spaced_files, f"{m.group(1)}.dp", rp)

            for m in re_rounded.finditer(text):
                arg = " ".join(m.group(1).split())
                add_hit(radii_counts, radii_files, f"RoundedCornerShape({arg})", rp)

            for _ in re_circle.finditer(text):
                add_hit(radii_counts, radii_files, "CircleShape", rp)

            for m in re_font_size.finditer(text):
                add_hit(font_size_counts, font_size_files, f"{m.group(1)}.sp", rp)

            for m in re_font_weight.finditer(text):
                add_hit(font_weight_counts, font_weight_files, m.group(1), rp)

            for m in re_font_family.finditer(text):
                fam = m.group(1) or f"R.font.{m.group(2)}"
                add_hit(font_family_counts, font_family_files, fam, rp)

            for m in re_elev.finditer(text):
                add_hit(elevation_counts, elevation_files, f"{m.group(1)}.dp", rp)
            for m in re_shadow.finditer(text):
                add_hit(elevation_counts, elevation_files, f"shadow:{m.group(1)}.dp", rp)
            for m in re_border.finditer(text):
                add_hit(border_counts, border_files, f"{m.group(1)}.dp", rp)

            for m in re_anim_api.finditer(text):
                add_hit(anim_api_counts, anim_api_files, m.group(1), rp)

            for m in re_tween.finditer(text):
                arg = m.group(1)
                dmatch = re.search(r"(?:durationMillis\s*=\s*)?(\d+)", arg)
                dur = f"{dmatch.group(1)}ms" if dmatch else "default(300ms)"
                add_hit(tween_dur_counts, tween_dur_files, dur, rp)

            for m in re_easing.finditer(text):
                add_hit(easing_counts, easing_files, m.group(1), rp)

            for m in re_spring.finditer(text):
                arg = " ".join(m.group(1).split()) or "default"
                add_hit(spring_counts, spring_files, f"spring({arg})", rp)

    def summarize(counter: Counter, fmap: dict, top_n: int = 40):
        return [
            {"value": k, "count": c, "top_files": top_files(fmap[k])}
            for k, c in counter.most_common(top_n)
        ]

    summary = {
        "stats": {
            "total_kt_files_main": len(kt_files),
            "ui_kt_files": len(ui_kt_files),
            "total_hex_color_calls": sum(hex_counts.values()),
            "distinct_hex_colors": len(hex_counts),
            "hex_outside_theme_calls": sum(hex_outside_theme.values()),
            "distinct_hex_outside_theme": len(hex_outside_theme),
            "total_dp_literals_ui": sum(dp_all.values()),
            "distinct_font_sizes": len(font_size_counts),
        },
        "colors_hex_top50": summarize(hex_outside_theme, hex_outside_files, 50),
        "colors_named": summarize(named_color_counts, named_color_files, 20),
        "font_sizes": summarize(font_size_counts, font_size_files, 40),
        "font_weights": summarize(font_weight_counts, font_weight_files, 20),
        "font_families": summarize(font_family_counts, font_family_files, 20),
        "padding_dp_top30": summarize(dp_padding, dp_padding_files, 30),
        "spaced_by_dp_top20": summarize(dp_spaced, dp_spaced_files, 20),
        "radii_top30": summarize(radii_counts, radii_files, 30),
        "elevation_top20": summarize(elevation_counts, elevation_files, 20),
        "border_widths": summarize(border_counts, border_files, 15),
        "animation_apis": summarize(anim_api_counts, anim_api_files, 25),
        "tween_durations": summarize(tween_dur_counts, tween_dur_files, 35),
        "easings": summarize(easing_counts, easing_files, 20),
        "springs_top25": summarize(spring_counts, spring_files, 25),
    }

    OUT_PATH.write_text(json.dumps(summary, indent=2), encoding="utf-8")
    print(f"Wrote {OUT_PATH} ({OUT_PATH.stat().st_size} bytes)")
    print("Stats:", json.dumps(summary["stats"]))


if __name__ == "__main__":
    main()
