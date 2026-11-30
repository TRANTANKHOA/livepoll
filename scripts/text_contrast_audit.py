#!/usr/bin/env python3
"""WCAG contrast audit for every text-bearing color pair in the LivePulse palette system.

Reads scripts/palettes.yml (via palettes.py) and computes contrast ratios for:
  - neutral text pairs (body, secondary, on-container chips)
  - semantic-as-text pairs (status colors as small text on tinted surfaces)
  - the winner-card accent
  - the web (vote.html) token pairs

AA thresholds: 4.5:1 normal text, 3:1 large text (>=18pt regular / >=14pt bold).
App badge/chip text is 11sp bold -> counts as NORMAL text (below 14pt-bold).
Review-lens palettes (grey, futuristic) intentionally break semantics; their
semantic failures are reported but tagged [lens].

Usage: python3 scripts/text_contrast_audit.py [palette ...]   (default: all)
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from palettes import load_palettes  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent


def hex2rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i : i + 2], 16) for i in (0, 2, 4))


def lum(rgb):
    def ch(v):
        v /= 255.0
        return v / 12.92 if v <= 0.03928 else ((v + 0.055) / 1.055) ** 2.4

    r, g, b = rgb
    return 0.2126 * ch(r) + 0.7152 * ch(g) + 0.0722 * ch(b)


def ratio(fg, bg):
    l1, l2 = sorted((lum(fg), lum(bg)), reverse=True)
    return (l1 + 0.05) / (l2 + 0.05)


def blend(fg, bg, a):
    """fg painted over bg at alpha a -> effective opaque color."""
    return tuple(round(f * a + b * (1 - a)) for f, b in zip(fg, bg))


def pairs(flat, theme):
    """(label, fg_token, bg_token_or_spec, threshold) for one theme."""
    s = f"_{theme}"
    tint = 0.15  # badge/chip selected background alpha over surface
    return [
        # --- neutral hierarchy ---
        ("body on background",        f"on_background{s}",  f"background{s}", 4.5),
        ("body on surface",           f"on_surface{s}",     f"surface{s}",    4.5),
        ("secondary text on surface", f"on_surface_variant{s}", f"surface{s}", 4.5),
        # --- container chip pairs ---
        ("on primaryContainer",       f"on_primary_container{s}", f"primary_container{s}", 4.5),
        ("on secondaryContainer",     f"on_secondary_container{s}", f"secondary_container{s}", 4.5),
        ("on tertiaryContainer",      f"on_tertiary_container{s}", f"tertiary_container{s}", 4.5),
        ("on primary (button text)",  f"on_primary{s}",     f"primary{s}",    4.5),
        ("on secondary",              f"on_secondary{s}",   f"secondary{s}",  4.5),
        # --- semantic colors AS TEXT (text-safe pairs, both themes) ---
        ("status active as text",     f"status_active_on{s}",  f"status_active_container{s}", 4.5),
        ("status maybe as text",      f"status_maybe_on{s}",   f"status_maybe_container{s}", 4.5),
        ("status ending as text",     f"status_ending_on{s}",  f"status_ending_container{s}", 4.5),
        ("status closed as text",     f"status_closed_on{s}",  f"status_closed_container{s}", 4.5),
        ("error as text",             f"error{s}",          f"surface{s}",    4.5),
        # --- accents as text (winner is theme-aware in code: bronze light, tertiary dark) ---
        ("winner accent on card",
         "top_winner_gold" if theme == "light" else "tertiary_dark",
         f"primary_container{s}", 4.5),
    ]


def web_pairs(flat, theme):
    s = f"_{theme}"
    return [
        ("web body text",          f"on_surface{s}",     f"background{s}", 4.5),
        ("web muted text",         f"on_surface_variant{s}", f"surface{s}", 4.5),
        ("web green badge text",   f"status_active_on{s}",  f"status_active_container{s}", 4.5),
        ("web amber badge text",   f"status_ending_on{s}",  f"status_ending_container{s}", 4.5),
        ("web danger text",        f"on_error_container{s}", f"error_container{s}", 4.5),
        ("web link/primary text",  f"primary{s}",        f"background{s}", 4.5),
    ]


def run(name, flat, is_lens):
    tint = 0.15
    print(f"\n=== {name} {'[review lens]' if is_lens else ''}")
    for theme in ("light", "dark"):
        print(f"  -- {theme}")
        for label, fg_t, bg_t, need in pairs(flat, theme) + web_pairs(flat, theme):
            fg = hex2rgb(flat[fg_t])
            if isinstance(bg_t, tuple) and bg_t[0] == "TINT":
                base = hex2rgb(flat[f"surface_{theme}"])
                bg = blend(hex2rgb(flat[bg_t[1]]), base, tint)
            else:
                bg = hex2rgb(flat[bg_t])
            r = ratio(fg, bg)
            ok = r >= need
            mark = "PASS" if ok else ("FAIL" if not is_lens else "fail[lens]")
            print(f"    {mark:11s} {r:5.2f}:1  {label}")


def main():
    palettes = load_palettes()
    wanted = sys.argv[1:] or [p for p in palettes if not palettes[p].get("abstract")]
    lens = {"grey", "futuristic"}
    failures = 0
    for name in wanted:
        if name not in palettes:
            print(f"unknown palette {name}")
            continue
        p = palettes[name]
        flat = {}
        for group, tokens in p.items():
            if isinstance(tokens, dict):
                flat.update(tokens)
        run(name, flat, name in lens)


if __name__ == "__main__":
    main()
