"""Convertit les drapeaux SVG de tools/raw/flags en WebP (app/src/main/assets/flags), avec Edge sans fenêtre.

    python -X utf8 tools/build_flags.py
"""
import base64
import json
import re
import subprocess
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
EDGE = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
WIDTH = 480


def ratio(svg):
    head = re.search(r"<svg[^>]*>", svg, re.S).group(0)
    box = re.search(r'viewBox\s*=\s*["\']([^"\']+)', head)
    if box:
        w, h = [float(v) for v in re.split(r"[\s,]+", box.group(1).strip())[2:]]
    else:
        w, h = [float(re.search(rf'\b{a}\s*=\s*["\']([\d.]+)', head).group(1)) for a in ("width", "height")]
    return h / w


def main():
    out = ROOT / "app/src/main/assets/flags"
    out.mkdir(parents=True, exist_ok=True)
    flags = []
    for f in sorted((ROOT / "tools/raw/flags").glob("*.svg")):
        flags.append([f.stem, round(WIDTH * ratio(f.read_text(encoding="utf-8"))), base64.b64encode(f.read_bytes()).decode()])
    page = """<!doctype html><meta charset=utf-8><body><script>
const flags=%s;(async()=>{for(const [id,h,data] of flags){const i=new Image();i.src='data:image/svg+xml;base64,'+data;
const p=document.createElement('p');try{await i.decode();const c=document.createElement('canvas');c.width=%d;c.height=h;
c.getContext('2d').drawImage(i,0,0,c.width,h);p.textContent=id+'|'+c.toDataURL('image/webp',0.92)}catch(e){p.textContent=id+'|ERREUR'}
document.body.append(p)}document.body.append('FINI')})()</script>""" % (json.dumps(flags), WIDTH)
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as tmp:
        html = Path(tmp) / "flags.html"
        html.write_text(page, encoding="utf-8")
        dom = subprocess.run([EDGE, "--headless=new", "--disable-gpu", f"--user-data-dir={tmp}/profile", "--virtual-time-budget=120000",
                              "--dump-dom", html.as_uri()], capture_output=True, timeout=300).stdout.decode("utf-8", "replace")
    found = dict(re.findall(r"<p>([A-Z]{2})\|data:image/webp;base64,([^<]+)</p>", dom))
    missing = [f[0] for f in flags if f[0] not in found]
    if missing:
        raise SystemExit(f"Drapeaux non convertis : {missing}")
    for name, data in found.items():
        (out / f"{name}.webp").write_bytes(base64.b64decode(data))
    print(f"{len(found)} drapeaux, {sum(f.stat().st_size for f in out.glob('*.webp')) // 1024} Ko")


if __name__ == "__main__":
    main()
