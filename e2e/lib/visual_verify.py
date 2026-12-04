#!/usr/bin/env python3
"""
Opaque-box visual, asset, and APK verification utility for XuperTV Android TV E2E tests.
Requires Python 3.11+ with Pillow, NumPy, and OpenCV (cv2).
"""

import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

import cv2  # noqa: F401
import numpy as np
from PIL import Image


ANDROID_NS = "{http://schemas.android.com/apk/res/android}"


def load_rgb(image_path: str) -> np.ndarray:
    p = Path(image_path)
    if not p.is_file() or p.stat().st_size == 0:
        raise FileNotFoundError(f"Image file missing or empty: {image_path}")
    with Image.open(p) as img:
        rgb = img.convert("RGB")
        return np.asarray(rgb, dtype=np.uint8)


def compute_luma(rgb: np.ndarray) -> np.ndarray:
    r = rgb[:, :, 0].astype(np.float32)
    g = rgb[:, :, 1].astype(np.float32)
    b = rgb[:, :, 2].astype(np.float32)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def parse_bounds(bounds_str: str):
    m = re.match(r"^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$", (bounds_str or "").strip())
    if not m:
        return None
    return tuple(int(m.group(i)) for i in range(1, 5))


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        while True:
            chunk = f.read(65536)
            if not chunk:
                break
            h.update(chunk)
    return h.hexdigest()


def cmd_check_splash(args) -> dict:
    frame_metrics = []
    errors = []
    brand_detected_any = False

    for fp in args.frames:
        rgb = load_rgb(fp)
        h, w, _ = rgb.shape
        luma = compute_luma(rgb)
        mean_luma = float(np.mean(luma))
        white_ratio = float(np.mean((rgb[:, :, 0] > 225) & (rgb[:, :, 1] > 225) & (rgb[:, :, 2] > 225)))

        # Outer border ring (top/bottom 12% and left/right 12%) should reflect dark #141414/#1C1C1C canvas
        border_mask = np.zeros((h, w), dtype=bool)
        bh, bw = max(1, int(h * 0.12)), max(1, int(w * 0.12))
        border_mask[:bh, :] = True
        border_mask[-bh:, :] = True
        border_mask[:, :bw] = True
        border_mask[:, -bw:] = True
        border_median_rgb = [int(np.median(rgb[border_mask, c])) for c in range(3)]

        # Center ROI (25%..75% W, 20%..80% H) for XuperTV logo/wordmark/ruby loader
        cx1, cx2 = int(w * 0.25), int(w * 0.75)
        cy1, cy2 = int(h * 0.20), int(h * 0.80)
        center = rgb[cy1:cy2, cx1:cx2]
        center_luma = compute_luma(center)
        ruby_pixels = int(np.sum((center[:, :, 0] > 160) & (center[:, :, 1] < 70) & (center[:, :, 2] < 75)))
        bright_pixels = int(np.sum(center_luma > 130))
        non_bg_pixels = int(np.sum(np.max(center, axis=2) > 48))

        if white_ratio > 0.15 or mean_luma > 85.0:
            errors.append(
                f"Bright/white flash detected in {fp}: mean_luma={mean_luma:.1f}, white_ratio={white_ratio:.3f}"
            )
        if max(border_median_rgb) > 55:
            errors.append(
                f"Splash outer background not dark (#141414/#1C1C1C) in {fp}: median_rgb={border_median_rgb}"
            )
        if ruby_pixels > 40 or bright_pixels > 150 or non_bg_pixels > 500:
            brand_detected_any = True

        frame_metrics.append(
            {
                "frame": fp,
                "shape": [w, h],
                "mean_luma": round(mean_luma, 2),
                "white_ratio": round(white_ratio, 4),
                "border_median_rgb": border_median_rgb,
                "center_ruby_pixels": ruby_pixels,
                "center_bright_pixels": bright_pixels,
                "center_non_bg_pixels": non_bg_pixels,
            }
        )

    if not brand_detected_any:
        errors.append("No XuperTV logo/wordmark/loader brand pixels detected in splash center ROI")

    transition_diff = None
    if args.home_frame:
        splash_rgb = load_rgb(args.frames[-1])
        home_rgb = load_rgb(args.home_frame)
        if splash_rgb.shape != home_rgb.shape:
            home_rgb = cv2.resize(home_rgb, (splash_rgb.shape[1], splash_rgb.shape[0]))
        diff = np.abs(splash_rgb.astype(np.int16) - home_rgb.astype(np.int16))
        mean_diff = float(np.mean(diff))
        changed_ratio = float(np.mean(np.max(diff, axis=2) > 15))
        transition_diff = {"mean_abs_diff": round(mean_diff, 2), "changed_ratio": round(changed_ratio, 4)}
        if mean_diff < 2.0 and changed_ratio < 0.02:
            errors.append(
                f"Splash did not visually transition to Home (mean_diff={mean_diff:.2f}, changed={changed_ratio:.4f})"
            )

    return {
        "ok": len(errors) == 0,
        "errors": errors,
        "frames": frame_metrics,
        "transition_to_home": transition_diff,
    }


def cmd_check_palette(args) -> dict:
    rgb = load_rgb(args.image)
    h, w, _ = rgb.shape
    luma = compute_luma(rgb)
    dark_ratio = float(np.mean(np.max(rgb, axis=2) < 62))
    max_luma = float(np.percentile(luma, 99.5))

    # Check UI chrome region for legacy template cyan (#38BDF8 -> R:56, G:189, B:248) or navy (#0A0E17)
    # Inspect chrome zones depending on screen so colorful movie poster art doesn't cause false positives
    if args.screen == "home":
        chrome = rgb[:, : max(1, int(w * 0.22))]  # left nav rail
    elif args.screen == "search":
        chrome = rgb[: max(1, int(h * 0.30)), :]  # top search bar & button
    elif args.screen in ("player_vod", "player_live"):
        chrome = np.vstack([rgb[: max(1, int(h * 0.18)), :], rgb[int(h * 0.72) :, :]])
    else:
        chrome = rgb

    # Legacy cyan #38BDF8 check (R < 95, G > 155, B > 215)
    legacy_cyan_ratio = float(
        np.mean((chrome[:, :, 0] < 95) & (chrome[:, :, 1] > 155) & (chrome[:, :, 2] > 215))
    )
    # Legacy navy #0A0E17 / #131A29 signature (B significantly higher than R in dark background)
    legacy_navy_ratio = float(
        np.mean(
            (chrome[:, :, 0] <= 24)
            & (chrome[:, :, 2] >= 20)
            & ((chrome[:, :, 2].astype(np.int16) - chrome[:, :, 0].astype(np.int16)) >= 10)
        )
    )

    ruby_pixels = int(np.sum((rgb[:, :, 0] > 165) & (rgb[:, :, 1] < 65) & (rgb[:, :, 2] < 70)))
    amber_gold_pixels = int(
        np.sum((rgb[:, :, 0] > 180) & (rgb[:, :, 1] > 120) & (rgb[:, :, 1] < 215) & (rgb[:, :, 2] < 105))
    )

    errors = []
    if dark_ratio < 0.25:
        errors.append(f"Insufficient dark OLED canvas ratio ({dark_ratio:.3f} < 0.25) for screen={args.screen}")
    if max_luma < 140.0 and args.screen != "splash":
        errors.append(f"Insufficient foreground text/UI contrast (p99.5 luma={max_luma:.1f} < 140)")
    if legacy_cyan_ratio > 0.008:
        errors.append(f"Legacy template cyan (#38BDF8) detected in UI chrome: ratio={legacy_cyan_ratio:.4f}")
    if legacy_navy_ratio > 0.20:
        errors.append(f"Legacy template navy (#0A0E17/#131A29) bias detected in UI chrome: ratio={legacy_navy_ratio:.4f}")

    return {
        "ok": len(errors) == 0,
        "errors": errors,
        "screen": args.screen,
        "metrics": {
            "dark_ratio": round(dark_ratio, 4),
            "p995_luma": round(max_luma, 2),
            "legacy_cyan_ratio": round(legacy_cyan_ratio, 5),
            "legacy_navy_ratio": round(legacy_navy_ratio, 5),
            "ruby_pixels": ruby_pixels,
            "amber_gold_pixels": amber_gold_pixels,
        },
    }


def cmd_check_detail_transition(args) -> dict:
    before = load_rgb(args.before)
    after = load_rgb(args.after)
    if before.shape != after.shape:
        after_resized = cv2.resize(after, (before.shape[1], before.shape[0]))
    else:
        after_resized = after

    diff = np.abs(before.astype(np.int16) - after_resized.astype(np.int16))
    mean_diff = float(np.mean(diff))
    changed_ratio = float(np.mean(np.max(diff, axis=2) > 15))
    after_luma = compute_luma(after_resized)
    dark_ratio = float(np.mean(np.max(after_resized, axis=2) < 62))
    bright_text_pixels = int(np.sum(after_luma > 165))

    errors = []
    if args.elapsed_ms is not None and args.elapsed_ms > args.max_ms:
        errors.append(f"Transition capture exceeded limit: {args.elapsed_ms:.1f}ms > {args.max_ms:.1f}ms")
    if mean_diff < 4.0 and changed_ratio < 0.06:
        errors.append(
            f"Screen did not transition within <{args.max_ms:.0f}ms (mean_diff={mean_diff:.2f}, changed={changed_ratio:.4f})"
        )
    if dark_ratio < 0.20:
        errors.append(f"Detail screen background is not dark (#0C0C0C): dark_ratio={dark_ratio:.3f}")
    if bright_text_pixels < 120:
        errors.append(f"Detail screen lacks visible provisional hero text/UI ({bright_text_pixels} bright pixels)")

    xml_matched = None
    if args.xml:
        xml_path = Path(args.xml)
        if not xml_path.is_file():
            errors.append(f"Detail UI XML missing: {args.xml}")
        else:
            tree = ET.parse(xml_path)
            texts = []
            for node in tree.getroot().iter("node"):
                t = (node.attrib.get("text") or "").strip()
                if t:
                    texts.append(t)
            joined = " | ".join(texts)
            has_play = any(re.search(r"Reproducir", t, re.IGNORECASE) for t in texts)
            has_back = any(re.search(r"Volver", t, re.IGNORECASE) for t in texts)
            xml_matched = {"has_play_button": has_play, "has_volver_button": has_back, "sample_texts": texts[:12]}
            if not (has_play or has_back):
                errors.append(f"Detail UI XML missing 'Reproducir'/'Volver' controls. Found: {joined[:200]}")

    return {
        "ok": len(errors) == 0,
        "errors": errors,
        "metrics": {
            "elapsed_ms": args.elapsed_ms,
            "max_ms": args.max_ms,
            "mean_abs_diff": round(mean_diff, 2),
            "changed_ratio": round(changed_ratio, 4),
            "dark_ratio": round(dark_ratio, 4),
            "bright_text_pixels": bright_text_pixels,
        },
        "xml_verification": xml_matched,
    }


def cmd_check_focus_visual(args) -> dict:
    before = load_rgb(args.before)
    after = load_rgb(args.after)
    if before.shape != after.shape:
        after = cv2.resize(after, (before.shape[1], before.shape[0]))
    h, w, _ = after.shape

    diff = np.abs(before.astype(np.int16) - after.astype(np.int16))
    mean_diff = float(np.mean(diff))
    changed_ratio = float(np.mean(np.max(diff, axis=2) > 15))

    errors = []
    if changed_ratio < 0.0015 and mean_diff < 0.5:
        errors.append(f"No visual change detected on D-pad focus movement (changed_ratio={changed_ratio:.5f})")

    ring_info = None
    if args.bounds:
        parsed = parse_bounds(args.bounds)
        if not parsed:
            errors.append(f"Invalid --bounds format: {args.bounds}")
        else:
            x1, y1, x2, y2 = parsed
            clipped_edges = []
            if x1 <= 0:
                clipped_edges.append("left")
            if y1 <= 0:
                clipped_edges.append("top")
            if x2 >= w:
                clipped_edges.append("right")
            if y2 >= h:
                clipped_edges.append("bottom")

            # Expand slightly to catch 2dp focus border around bounds
            pad = 6
            rx1, ry1 = max(0, x1 - pad), max(0, y1 - pad)
            rx2, ry2 = min(w, x2 + pad), min(h, y2 + pad)
            roi = after[ry1:ry2, rx1:rx2]
            if roi.size > 0:
                # Sample outer 10px perimeter strips of ROI
                t = 10
                strips = np.concatenate(
                    [
                        roi[:t, :, :].reshape(-1, 3),
                        roi[-t:, :, :].reshape(-1, 3),
                        roi[:, :t, :].reshape(-1, 3),
                        roi[:, -t:, :].reshape(-1, 3),
                    ],
                    axis=0,
                )
                white_ring_pixels = int(
                    np.sum((strips[:, 0] >= 185) & (strips[:, 1] >= 185) & (strips[:, 2] >= 185))
                )
                ruby_ring_pixels = int(
                    np.sum((strips[:, 0] >= 180) & (strips[:, 1] <= 75) & (strips[:, 2] <= 75))
                )
                ring_info = {
                    "bounds": [x1, y1, x2, y2],
                    "clipped_edges": clipped_edges,
                    "white_ring_pixels": white_ring_pixels,
                    "ruby_ring_pixels": ruby_ring_pixels,
                }
                if args.check_ring and white_ring_pixels < 20 and ruby_ring_pixels < 20:
                    errors.append(
                        f"Expected visible focus ring (#FFFFFF or #E50914) around {args.bounds}, found white={white_ring_pixels}, ruby={ruby_ring_pixels}"
                    )
            if args.check_ring and clipped_edges:
                errors.append(f"Focused bounds {args.bounds} touch/clip screen edge(s): {clipped_edges}")

    return {
        "ok": len(errors) == 0,
        "errors": errors,
        "metrics": {"mean_abs_diff": round(mean_diff, 2), "changed_ratio": round(changed_ratio, 5)},
        "ring_info": ring_info,
    }


def cmd_check_player(args) -> dict:
    rgb = load_rgb(args.image)
    h, w, _ = rgb.shape
    luma = compute_luma(rgb)
    errors = []
    metrics = {"mode": args.mode, "shape": [w, h]}

    top_bar = rgb[: int(h * 0.20), :]
    mid_stage = rgb[int(h * 0.18) : int(h * 0.75), :]
    bottom_osd = rgb[int(h * 0.72) :, :]

    if args.mode == "vod":
        ruby_seek = int(np.sum((bottom_osd[:, :, 0] > 170) & (bottom_osd[:, :, 1] < 65) & (bottom_osd[:, :, 2] < 65)))
        bright_hud = int(np.sum(compute_luma(bottom_osd) > 165))
        metrics["bottom_ruby_pixels"] = ruby_seek
        metrics["bottom_bright_pixels"] = bright_hud
        if bright_hud < 120:
            errors.append(f"VOD Player bottom OSD controls/timers not visible (bright_pixels={bright_hud})")
        if ruby_seek < 30:
            errors.append(f"VOD Player Ruby Cinema (#E50914) seekbar/accent not detected in bottom OSD (ruby={ruby_seek})")

    elif args.mode == "live":
        live_badge_red = int(np.sum((top_bar[:, :, 0] > 180) & (top_bar[:, :, 1] < 75) & (top_bar[:, :, 2] < 75)))
        bottom_ruby_seek = int(
            np.sum((bottom_osd[:, :, 0] > 170) & (bottom_osd[:, :, 1] < 65) & (bottom_osd[:, :, 2] < 65))
        )
        metrics["top_live_red_pixels"] = live_badge_red
        metrics["bottom_ruby_pixels"] = bottom_ruby_seek
        if live_badge_red < 25:
            errors.append(f"Live TV 'EN VIVO' red/ruby badge not detected in top bar (red_pixels={live_badge_red})")

    elif args.mode == "error":
        center = rgb[int(h * 0.25) : int(h * 0.75), int(w * 0.20) : int(w * 0.80)]
        center_dark = float(np.mean(np.max(center, axis=2) < 55))
        center_bright = int(np.sum(compute_luma(center) > 150))
        metrics["center_dark_ratio"] = round(center_dark, 3)
        metrics["center_bright_pixels"] = center_bright
        if center_dark < 0.40 or center_bright < 100:
            errors.append(
                f"Player error dialog styling check failed (dark={center_dark:.3f}, bright={center_bright})"
            )

    elif args.mode == "playing_diff":
        if not args.image2:
            errors.append("--image2 is required for --mode playing_diff")
        else:
            rgb2 = load_rgb(args.image2)
            if rgb2.shape != rgb.shape:
                rgb2 = cv2.resize(rgb2, (w, h))
            mid2 = rgb2[int(h * 0.18) : int(h * 0.75), :]
            diff = np.abs(mid_stage.astype(np.int16) - mid2.astype(np.int16))
            changed = float(np.mean(np.max(diff, axis=2) > 10))
            metrics["stage_changed_ratio"] = round(changed, 4)
            if changed < 0.005:
                errors.append(f"Video stage appears frozen across playback frames (changed={changed:.4f})")

    return {"ok": len(errors) == 0, "errors": errors, "metrics": metrics}


def resolve_xml_color(value: str, colors_map: dict) -> str:
    val = (value or "").strip()
    if val.startswith("@color/"):
        key = val[len("@color/") :]
        return colors_map.get(key, val).upper()
    return val.upper()


def cmd_check_assets(args) -> dict:
    res_dir = Path(args.res_dir)
    errors = []
    warnings = []
    checked = {}

    if not res_dir.is_dir():
        return {"ok": False, "errors": [f"Missing res directory: {res_dir}"], "checked": {}}

    # 1. TV Banner check
    banner_candidates = [
        res_dir / "drawable-xhdpi" / "tv_banner.png",
        res_dir / "drawable-mdpi" / "tv_banner.png",
        res_dir / "drawable-nodpi" / "tv_banner.png",
    ]
    banner_found = [p for p in banner_candidates if p.is_file()]
    legacy_banner_xml = res_dir / "drawable" / "tv_banner.xml"
    if not banner_found:
        errors.append("Missing PNG tv_banner.png in drawable-xhdpi / drawable-mdpi / drawable-nodpi")
    else:
        bp = banner_found[0]
        with Image.open(bp) as im:
            bw, bh = im.size
        ratio = bw / float(bh) if bh else 0.0
        checked["tv_banner"] = {"path": str(bp), "width": bw, "height": bh, "aspect": round(ratio, 3)}
        if abs(ratio - (16.0 / 9.0)) > 0.05 or bw < 320:
            errors.append(f"tv_banner.png invalid dimensions {bw}x{bh} (expected 16:9 e.g. 640x360 or 320x180)")
    if legacy_banner_xml.is_file():
        errors.append(f"Legacy placeholder drawable/tv_banner.xml still exists: {legacy_banner_xml}")

    # 2. Launcher mipmaps + adaptive icon check
    densities = ["mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"]
    mipmap_status = {}
    for d in densities:
        mdir = res_dir / f"mipmap-{d}"
        icon_files = [mdir / n for n in ("ic_launcher.png", "ic_launcher.webp") if (mdir / n).is_file()]
        round_files = [mdir / n for n in ("ic_launcher_round.png", "ic_launcher_round.webp") if (mdir / n).is_file()]
        if not icon_files or not round_files:
            errors.append(f"Missing launcher icon/roundIcon raster in mipmap-{d}")
        else:
            arr = load_rgb(str(icon_files[0]))
            # Stock green robot signature: dominant Android green (#3DDC84) > 25% of icon
            green_robot_ratio = float(
                np.mean((arr[:, :, 1] > 165) & (arr[:, :, 0] < 100) & (arr[:, :, 2] < 160))
            )
            mipmap_status[d] = {
                "icon": icon_files[0].name,
                "round": round_files[0].name,
                "shape": [int(arr.shape[1]), int(arr.shape[0])],
                "green_robot_ratio": round(green_robot_ratio, 4),
            }
            if green_robot_ratio > 0.25:
                errors.append(f"mipmap-{d}/{icon_files[0].name} looks like stock green Android robot ({green_robot_ratio:.2f})")

    anydpi = res_dir / "mipmap-anydpi-v26"
    for xml_name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        if not (anydpi / xml_name).is_file():
            errors.append(f"Missing adaptive icon XML: mipmap-anydpi-v26/{xml_name}")
    checked["mipmaps"] = mipmap_status

    # Check ic_launcher_background.xml does not contain stock green #3DDC84
    bg_xml = res_dir / "drawable" / "ic_launcher_background.xml"
    if bg_xml.is_file():
        bg_txt = bg_xml.read_text(encoding="utf-8", errors="ignore")
        if "#3DDC84" in bg_txt.upper():
            errors.append("drawable/ic_launcher_background.xml still contains stock green #3DDC84")

    # 3. Brand/placeholder/OSD assets
    nodpi = res_dir / "drawable-nodpi"
    logo_mark = nodpi / "xuper_logo_mark.png"
    if not logo_mark.is_file() or logo_mark.stat().st_size == 0:
        errors.append("Missing drawable-nodpi/xuper_logo_mark.png")
    else:
        with Image.open(logo_mark) as im:
            checked["xuper_logo_mark"] = {"size": list(im.size)}

    placeholder_candidates = [nodpi / "bg_placeholder_vertical.png", nodpi / "bg_placehoder_vertical.png"]
    if not any(p.is_file() and p.stat().st_size > 0 for p in placeholder_candidates):
        warnings.append("Missing drawable-nodpi/bg_placeholder_vertical.png fallback asset")

    # 4. Themes & colors (#141414 dark cold-start)
    colors_map = {}
    colors_xml = res_dir / "values" / "colors.xml"
    if colors_xml.is_file():
        ctree = ET.parse(colors_xml)
        for cnode in ctree.getroot().findall("color"):
            cname = cnode.attrib.get("name")
            if cname and cnode.text:
                colors_map[cname] = cnode.text.strip()

    for rel_theme in ("values/themes.xml", "values-v31/themes.xml"):
        tpath = res_dir / rel_theme
        if not tpath.is_file():
            errors.append(f"Missing theme file: {rel_theme}")
            continue
        txt = tpath.read_text(encoding="utf-8", errors="ignore")
        if "Theme.Material.Light" in txt:
            errors.append(f"{rel_theme} still inherits Theme.Material.Light (causes white flash)")
        ttree = ET.parse(tpath)
        styles = {s.attrib.get("name"): s for s in ttree.getroot().findall("style")}
        if "Theme.XuperTV" not in styles:
            errors.append(f"{rel_theme} missing style Theme.XuperTV")
        else:
            bg_item = None
            for item in styles["Theme.XuperTV"].findall("item"):
                if item.attrib.get("name") == "android:windowBackground":
                    bg_item = resolve_xml_color(item.text or "", colors_map)
            checked[rel_theme] = {"windowBackground": bg_item}
            if bg_item not in ("#141414", "#FF141414"):
                errors.append(f"{rel_theme} Theme.XuperTV android:windowBackground={bg_item}, expected #141414")

    # 5. AndroidManifest.xml
    if args.manifest:
        mpath = Path(args.manifest)
        if not mpath.is_file():
            errors.append(f"Missing AndroidManifest.xml: {mpath}")
        else:
            mtree = ET.parse(mpath)
            app_node = mtree.getroot().find("application")
            if app_node is None:
                errors.append("AndroidManifest.xml missing <application>")
            else:
                banner_attr = app_node.attrib.get(f"{ANDROID_NS}banner")
                icon_attr = app_node.attrib.get(f"{ANDROID_NS}icon")
                round_attr = app_node.attrib.get(f"{ANDROID_NS}roundIcon")
                theme_attr = app_node.attrib.get(f"{ANDROID_NS}theme")
                mtxt = mpath.read_text(encoding="utf-8", errors="ignore")
                has_leanback = "android.intent.category.LEANBACK_LAUNCHER" in mtxt
                checked["manifest"] = {
                    "banner": banner_attr,
                    "icon": icon_attr,
                    "roundIcon": round_attr,
                    "theme": theme_attr,
                    "leanback_launcher": has_leanback,
                }
                if banner_attr != "@drawable/tv_banner":
                    errors.append(f"Manifest android:banner='{banner_attr}', expected '@drawable/tv_banner'")
                if icon_attr != "@mipmap/ic_launcher":
                    errors.append(f"Manifest android:icon='{icon_attr}', expected '@mipmap/ic_launcher'")
                if round_attr != "@mipmap/ic_launcher_round":
                    errors.append(f"Manifest android:roundIcon='{round_attr}', expected '@mipmap/ic_launcher_round'")
                if not has_leanback:
                    errors.append("Manifest missing LEANBACK_LAUNCHER intent category")

    return {"ok": len(errors) == 0, "errors": errors, "warnings": warnings, "checked": checked}


def cmd_check_apk_sync(args) -> dict:
    apk_dir = Path(args.apk_dir)
    app_apk = apk_dir / "app-debug.apk"
    synced_apk = apk_dir / "XuperTV-AndroidTV.apk"
    errors = []
    info = {}

    if not app_apk.is_file():
        errors.append(f"Missing primary APK: {app_apk}")
    if not synced_apk.is_file():
        errors.append(f"Missing synced APK: {synced_apk}")

    if app_apk.is_file() and synced_apk.is_file():
        h1 = sha256_file(app_apk)
        h2 = sha256_file(synced_apk)
        s1 = app_apk.stat().st_size
        s2 = synced_apk.stat().st_size
        info["app_debug"] = {"size": s1, "sha256": h1}
        info["xuper_synced"] = {"size": s2, "sha256": h2}
        if h1 != h2 or s1 != s2:
            errors.append(f"APK mismatch: app-debug.apk ({h1[:12]}, {s1}B) != XuperTV-AndroidTV.apk ({h2[:12]}, {s2}B)")
        if s1 < 1_000_000:
            errors.append(f"APK unexpectedly small ({s1} bytes)")

        with zipfile.ZipFile(app_apk, "r") as zf:
            names = zf.namelist()
            has_manifest = "AndroidManifest.xml" in names
            has_dex = any(n.startswith("classes") and n.endswith(".dex") for n in names)
            has_banner_png = any(n.endswith("tv_banner.png") for n in names)
            has_legacy_banner_xml = any(n.endswith("drawable/tv_banner.xml") for n in names)
            has_logo_mark = any("xuper_logo_mark" in n for n in names)
            info["zip_entries"] = {
                "has_manifest": has_manifest,
                "has_dex": has_dex,
                "has_banner_png": has_banner_png,
                "has_legacy_banner_xml": has_legacy_banner_xml,
                "has_logo_mark": has_logo_mark,
            }
            if not (has_manifest and has_dex):
                errors.append("APK missing AndroidManifest.xml or classes*.dex")
            if not has_banner_png:
                errors.append("APK does not contain tv_banner.png (rebuild needed after M1 assets)")
            if has_legacy_banner_xml:
                errors.append("APK still contains legacy drawable/tv_banner.xml")

    if args.aapt2 and app_apk.is_file():
        aapt2_path = Path(args.aapt2)
        if not aapt2_path.is_file():
            errors.append(f"aapt2 executable not found: {aapt2_path}")
        else:
            proc = subprocess.run(
                [str(aapt2_path), "dump", "badging", str(app_apk)],
                capture_output=True,
                text=True,
                encoding="utf-8",
                errors="replace",
            )
            combined = (proc.stdout or "") + "\n" + (proc.stderr or "")
            info["aapt2_exit"] = proc.returncode
            has_pkg = "package: name='com.xupertv.androidtv'" in combined
            has_act = "launchable-activity: name='com.xupertv.androidtv.MainActivity'" in combined
            has_banner = "application-banner:" in combined
            has_icon = "application-icon-" in combined
            info["aapt2_checks"] = {
                "package": has_pkg,
                "launchable_activity": has_act,
                "application_banner": has_banner,
                "application_icon": has_icon,
            }
            if proc.returncode != 0:
                errors.append(f"aapt2 dump badging failed (exit {proc.returncode})")
            if not (has_pkg and has_act and has_banner and has_icon):
                errors.append(f"aapt2 badging missing required TV metadata: {info['aapt2_checks']}")

    return {"ok": len(errors) == 0, "errors": errors, "info": info}


def build_parser() -> argparse.ArgumentParser:
    p = argparse.ArgumentParser(description="XuperTV Android TV visual and APK verification tool")
    sub = p.add_subparsers(dest="command", required=True)

    sp = sub.add_parser("check-splash", help="Verify cold start & animated splash screenshots")
    sp.add_argument("--frames", nargs="+", required=True, help="Splash frame PNG paths")
    sp.add_argument("--home-frame", help="Post-splash Home frame PNG path")

    sp = sub.add_parser("check-palette", help="Verify Ruby Cinema palette & absence of legacy cyan/navy")
    sp.add_argument("--image", required=True, help="Screenshot PNG path")
    sp.add_argument(
        "--screen",
        required=True,
        choices=["home", "detail", "search", "player_vod", "player_live", "splash"],
    )

    sp = sub.add_parser("check-detail-transition", help="Verify <500ms Detail transition visuals & XML")
    sp.add_argument("--before", required=True, help="Home frame before DPAD_CENTER")
    sp.add_argument("--after", required=True, help="Detail frame captured <500ms after DPAD_CENTER")
    sp.add_argument("--xml", help="Optional uiautomator dump XML confirming Detail nodes")
    sp.add_argument("--elapsed-ms", type=float, help="Measured on-device capture elapsed ms")
    sp.add_argument("--max-ms", type=float, default=500.0, help="Latency threshold in ms")

    sp = sub.add_parser("check-focus-visual", help="Verify D-pad focus change, ring visibility, and non-clipping")
    sp.add_argument("--before", required=True, help="Screenshot before D-pad move")
    sp.add_argument("--after", required=True, help="Screenshot after D-pad move")
    sp.add_argument("--bounds", help="Focused node bounds '[x1,y1][x2,y2]'")
    sp.add_argument("--check-ring", action="store_true", help="Assert #FFFFFF/#E50914 perimeter ring & no edge clip")

    sp = sub.add_parser("check-player", help="Verify TvPlayerScreen VOD/Live/Error/Playback frames")
    sp.add_argument("--image", required=True, help="Player screenshot PNG path")
    sp.add_argument("--mode", required=True, choices=["vod", "live", "error", "playing_diff"])
    sp.add_argument("--image2", help="Second frame for playing_diff")

    sp = sub.add_parser("check-assets", help="Verify res/ icons, banner, brand assets, themes, and manifest")
    sp.add_argument("--res-dir", required=True, help="Path to app/src/main/res")
    sp.add_argument("--manifest", help="Path to AndroidManifest.xml")
    sp.add_argument("--reference-ui", help="Optional path to webOS reference ui folder")

    sp = sub.add_parser("check-apk-sync", help="Verify app-debug.apk and XuperTV-AndroidTV.apk sync & aapt2 badging")
    sp.add_argument("--apk-dir", required=True, help="Path to app/build/outputs/apk/debug")
    sp.add_argument("--aapt2", help="Path to aapt2.exe")

    return p


def main() -> int:
    parser = build_parser()
    args = parser.parse_args()
    dispatch = {
        "check-splash": cmd_check_splash,
        "check-palette": cmd_check_palette,
        "check-detail-transition": cmd_check_detail_transition,
        "check-focus-visual": cmd_check_focus_visual,
        "check-player": cmd_check_player,
        "check-assets": cmd_check_assets,
        "check-apk-sync": cmd_check_apk_sync,
    }
    try:
        result = dispatch[args.command](args)
    except Exception as exc:
        result = {"ok": False, "errors": [f"{type(exc).__name__}: {exc}"]}

    print(json.dumps(result, indent=2))
    return 0 if result.get("ok") else 1


if __name__ == "__main__":
    sys.exit(main())
