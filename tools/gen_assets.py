#!/usr/bin/env python3
"""Generate self-contained UrikamiOS and MikuOS wallpaper assets.

Requires rsvg-convert (librsvg2-bin) to emit PNGs for Plasma wallpaper plugins.
The SVG artwork is original and generated locally at build/install time.
"""
from pathlib import Path
import subprocess, shutil, sys

ROOT = Path(__file__).resolve().parents[1]
SOURCES = {
 "UrikamiOS": """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1920 1080">
<defs>
 <linearGradient id="b" x2="1" y2="1"><stop stop-color="#100d07"/><stop offset=".55" stop-color="#2a1c06"/><stop offset="1" stop-color="#5e3a00"/></linearGradient>
 <radialGradient id="g"><stop stop-color="#ffb000" stop-opacity=".75"/><stop offset="1" stop-color="#ff8a00" stop-opacity="0"/></radialGradient>
 <linearGradient id="p" x2="1" y2="1"><stop stop-color="#ffb000" stop-opacity=".28"/><stop offset="1" stop-color="#ff8a00" stop-opacity=".03"/></linearGradient>
 <filter id="blur"><feGaussianBlur stdDeviation="26"/></filter>
</defs>
<rect width="1920" height="1080" fill="url(#b)"/>
<ellipse cx="1450" cy="820" rx="780" ry="600" fill="url(#g)"/>
<g filter="url(#blur)" opacity=".55"><path d="M1520 1120 L-180 -80 L80 -80Z" fill="#ffb000"/><path d="M1520 1120 L260 -80 L490 -80Z" fill="#ffd166"/></g>
<g fill="url(#p)" stroke="#ffd166" stroke-opacity=".3" stroke-width="3">
<rect x="1020" y="160" width="520" height="340" rx="20" transform="rotate(-7 1020 160)"/>
<rect x="1170" y="280" width="460" height="300" rx="20" transform="rotate(-7 1170 280)"/>
<rect x="1320" y="400" width="400" height="260" rx="20" transform="rotate(-7 1320 400)"/>
</g>
<g fill="#ffd166" opacity=".24">
<circle cx="210" cy="180" r="3"/><circle cx="550" cy="330" r="5"/><circle cx="770" cy="810" r="4"/><circle cx="1560" cy="180" r="3"/><circle cx="1720" cy="850" r="5"/>
</g></svg>""",
 "MikuOS": """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1920 1080">
<defs>
 <linearGradient id="b" x2="1" y2="1"><stop stop-color="#071a1f"/><stop offset=".5" stop-color="#0f3d44"/><stop offset="1" stop-color="#1a6a6f"/></linearGradient>
 <radialGradient id="p"><stop stop-color="#ff7ab8" stop-opacity=".45"/><stop offset="1" stop-color="#ff7ab8" stop-opacity="0"/></radialGradient>
 <radialGradient id="t"><stop stop-color="#39c5bb" stop-opacity=".55"/><stop offset="1" stop-color="#39c5bb" stop-opacity="0"/></radialGradient>
 <linearGradient id="bar" y2="1"><stop stop-color="#ff7ab8"/><stop offset=".4" stop-color="#8ff0e6"/><stop offset="1" stop-color="#39c5bb"/></linearGradient>
 <filter id="blur"><feGaussianBlur stdDeviation="18"/></filter>
</defs>
<rect width="1920" height="1080" fill="url(#b)"/><ellipse cx="280" cy="180" rx="760" ry="700" fill="url(#p)"/><ellipse cx="1520" cy="880" rx="880" ry="720" fill="url(#t)"/>
<g fill="none" stroke-width="4" opacity=".34"><circle cx="1180" cy="400" r="170" stroke="#39c5bb"/><circle cx="1180" cy="400" r="240" stroke="#ff7ab8"/><circle cx="1180" cy="400" r="310" stroke="#39c5bb"/><circle cx="1180" cy="400" r="380" stroke="#ff7ab8"/></g>
<g filter="url(#blur)" fill="none" stroke-width="55" opacity=".7"><path d="M-100 760 C300 420 700 980 1100 600 S1700 280 2050 520" stroke="#39c5bb"/><path d="M-100 860 C320 560 760 1040 1160 700 S1740 420 2050 640" stroke="#ff7ab8"/></g>
<g fill="url(#bar)" opacity=".82">
<rect x="30" y="820" width="18" height="180" rx="9"/><rect x="72" y="710" width="18" height="290" rx="9"/><rect x="114" y="760" width="18" height="240" rx="9"/><rect x="156" y="640" width="18" height="360" rx="9"/><rect x="198" y="735" width="18" height="265" rx="9"/><rect x="240" y="590" width="18" height="410" rx="9"/><rect x="282" y="690" width="18" height="310" rx="9"/><rect x="324" y="790" width="18" height="210" rx="9"/><rect x="366" y="670" width="18" height="330" rx="9"/><rect x="408" y="740" width="18" height="260" rx="9"/><rect x="450" y="620" width="18" height="380" rx="9"/><rect x="492" y="800" width="18" height="200" rx="9"/>
</g>
<g fill="none" stroke="#b8fff7" stroke-width="3" opacity=".2"><path d="M150 120 L220 80 L290 120 L290 200 L220 240 L150 200Z"/><path d="M1680 140 L1750 100 L1820 140 L1820 220 L1750 260 L1680 220Z"/></g>
</svg>"""
}
for name, svg in SOURCES.items():
    osid = "urikami" if name == "UrikamiOS" else "miku"
    source_dir = ROOT / "tools" / "wallpaper-src"
    image_dir = ROOT / "os" / osid / "wallpapers" / name / "contents" / "images"
    source_dir.mkdir(parents=True, exist_ok=True)
    image_dir.mkdir(parents=True, exist_ok=True)
    (source_dir / f"{name}.svg").write_text(svg + "\n", encoding="utf-8")
    tool = shutil.which("rsvg-convert")
    if not tool:
        print("rsvg-convert missing; SVG source generated but Plasma PNG export skipped", file=sys.stderr)
        continue
    tmp = source_dir / f"{name}.tmp.svg"
    tmp.write_text(svg + "\n", encoding="utf-8")
    try:
        for w, h in ((1920, 1080), (2560, 1440)):
            subprocess.run([tool, "-w", str(w), "-h", str(h), "-o", str(image_dir / f"{w}x{h}.png"), str(tmp)], check=True)
    finally:
        tmp.unlink(missing_ok=True)
    print(f"Generated {name} wallpaper PNGs")
print("UrikamiOS and MikuOS artwork ready")
