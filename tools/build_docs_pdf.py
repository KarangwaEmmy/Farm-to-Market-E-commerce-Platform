"""Render the Markdown docs to print-quality PDFs via HTML + headless Edge.

Markdown sources stay untouched; DOCX deliverables are built separately.
Usage: python tools/build_docs_pdf.py [name ...]
"""

import hashlib
import os
import re
import subprocess
import sys
import time
from pathlib import Path

import markdown
import pymupdf as fitz

ROOT = Path(r"D:\E-FARM")
OUT = ROOT / "deliverables"
DIAG = ROOT / "docs" / "diagrams"
BUILD = ROOT / "target" / "pdfbuild"
EDGE = Path(r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe")
MMDC = Path(
    r"C:\Users\ekara\AppData\Local\npm-cache\_npx\668c188756b835f3\node_modules\.bin\mmdc.cmd"
)
PUPPETEER = r"C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe"

DOCS = [
    {"src": "README.md", "out": "Farm-to-Market-README", "title": "Farm-to-Market Platform",
     "subtitle": "Project README", "cover": False},
    {"src": "docs/architecture.md", "out": "Farm-to-Market-Architecture", "title": "Farm-to-Market Platform",
     "subtitle": "Architecture", "cover": False},
    {"src": "docs/database-design.md", "out": "Farm-to-Market-Database-Design",
     "title": "Farm-to-Market Platform", "subtitle": "Database Design", "cover": False},
    {"src": "docs/technical-report.md", "out": "Farm-to-Market-Technical-Report",
     "title": "Farm-to-Market Platform", "subtitle": "Technical Report", "cover": True},
]

CSS = """
@page { size: A4; margin: 19mm 17mm 20mm 17mm; }
* { box-sizing: border-box; }
html { -webkit-print-color-adjust: exact; }
body { font-family: Calibri, "Segoe UI", Arial, sans-serif; font-size: 10.5pt;
       line-height: 1.45; color: #1c1c1c; margin: 0; }
h1, h2, h3, h4 { color: #1f5138; font-weight: 700; break-after: avoid; }
h2 { font-size: 16pt; margin: 20pt 0 8pt; border-bottom: 1.5pt solid #2e6b4f;
     padding-bottom: 3pt; }
h3 { font-size: 12.5pt; margin: 14pt 0 5pt; }
h4 { font-size: 11pt; margin: 12pt 0 4pt; color: #2e6b4f; }
p { margin: 0 0 7pt; text-align: justify; }
a { color: #2e6b4f; }
ul, ol { margin: 0 0 8pt 0; padding-left: 18pt; }
li { margin-bottom: 2.5pt; }
strong { color: #143a27; }
hr { border: none; border-top: 0.75pt solid #c9d6cf; margin: 14pt 0; }
table { width: 100%; border-collapse: collapse; font-size: 8.8pt; margin: 6pt 0 12pt; }
th { background: #2e6b4f; color: #fff; text-align: left; padding: 4.5pt 5pt;
     border: 0.5pt solid #2e6b4f; }
td { border: 0.5pt solid #c9d6cf; padding: 4pt 5pt; vertical-align: top; }
tbody tr:nth-child(even) td { background: #f2f6f3; }
tr { break-inside: avoid; }
code { font-family: Consolas, "Courier New", monospace; font-size: 9pt;
       background: #eef2ef; padding: 0.5pt 2.5pt; border-radius: 2pt; }
pre { background: #f2f4f3; border: 0.5pt solid #d8e0da; border-left: 3pt solid #2e6b4f;
      padding: 7pt 9pt; font-size: 8.6pt; line-height: 1.35; white-space: pre-wrap;
      word-break: break-word; break-inside: avoid; margin: 6pt 0 10pt; }
pre code { background: none; padding: 0; font-size: inherit; }
blockquote { margin: 6pt 0 10pt; padding: 5pt 10pt; border-left: 3pt solid #8fb39e;
             background: #f4f7f5; color: #333; }
figure { margin: 10pt 0 12pt; text-align: center; break-inside: avoid; }
figure img { max-width: 100%; max-height: 212mm; width: auto; height: auto; }
figcaption { font-size: 8.8pt; color: #4a5a51; margin-top: 4pt; font-style: italic; }
.cover { height: 250mm; display: flex; flex-direction: column; break-after: page; }
.cover .band { background: #1f5138; color: #fff; padding: 18mm 14mm 14mm; }
.cover h1 { color: #fff; font-size: 30pt; margin: 0 0 6pt; line-height: 1.15; }
.cover .sub { font-size: 16pt; color: #cfe3d7; }
.cover .meta { padding: 12mm 14mm; font-size: 11pt; line-height: 1.9; color: #333; }
.titleblock { border-bottom: 2.5pt solid #2e6b4f; margin-bottom: 12pt; padding-bottom: 6pt; }
.titleblock h1 { font-size: 24pt; margin: 0; }
.titleblock .sub { color: #4a5a51; font-size: 12pt; margin-top: 2pt; }
.toc { break-after: page; }
.toc h2 { border-bottom: 1.5pt solid #2e6b4f; }
.toc-row { display: flex; font-size: 10pt; margin: 2.2pt 0; }
.toc-row .t { flex: 0 1 auto; }
.toc-row .dots { flex: 1 1 auto; border-bottom: 0.75pt dotted #9aa9a0; margin: 0 4pt 2.5pt; }
.toc-row .p { flex: 0 0 auto; color: #333; }
.toc-row.lvl3 { padding-left: 14pt; font-size: 9.4pt; color: #333; }
"""

COVER_HTML = """
<div class="cover">
  <div class="band">
    <div style="font-size:10pt;letter-spacing:2pt;color:#cfe3d7;margin-bottom:10mm;">WEB SERVICES AND SERVICE-ORIENTED ARCHITECTURE</div>
    <h1>Farm-to-Market<br/>E-commerce Platform</h1>
    <div class="sub">Technical Project Report</div>
  </div>
  <div class="meta">
    <div><strong>Project:</strong> Final examination build &mdash; agricultural e-commerce backend</div>
    <div><strong>Student:</strong> <em>fill in</em></div>
    <div><strong>Course:</strong> Web Services and SOA</div>
    <div><strong>Date:</strong> November 2026</div>
    <div><strong>Stack:</strong> Spring Boot 3.3.5 &middot; Java 17 &middot; PostgreSQL 16 &middot; Flyway</div>
  </div>
</div>
"""


def render_mermaid(source: str) -> Path:
    digest = hashlib.sha1(source.encode("utf-8")).hexdigest()[:16]
    png = DIAG / f"{digest}.png"
    if png.exists() and png.stat().st_size > 0:
        return png
    mmd = BUILD / f"{digest}.mmd"
    mmd.write_text(source, encoding="utf-8")
    env = dict(os.environ, PUPPETEER_EXECUTABLE_PATH=PUPPETEER)
    subprocess.run(
        [str(MMDC), "-i", str(mmd), "-o", str(png), "-b", "white", "-e", "png",
         "--size", "2200", "--scale", "1"],
        check=True, env=env, capture_output=True, text=True, timeout=240,
    )
    return png


def caption_for(text: str, pos: int, index: int) -> str:
    headings = re.findall(r"^#{1,4}\s+(.+)$", text[:pos], flags=re.M)
    label = headings[-1].strip() if headings else "Diagram"
    label = re.sub(r"^\d+(\.\d+)*\.?\s+", "", label)
    label = re.sub(r"\s*[—–-]\s*", " — ", label)
    return f"Figure {index} — {label}"


def prepare_markdown(doc: dict) -> tuple[str, list[dict]]:
    raw = (ROOT / doc["src"]).read_text(encoding="utf-8")
    counter = {"n": 0}
    captions = []

    def repl(match: re.Match) -> str:
        counter["n"] += 1
        image = render_mermaid(match.group(1).strip())
        cap = caption_for(raw, match.start(), counter["n"])
        src = Path(os.path.relpath(image, BUILD)).as_posix()
        captions.append({"n": counter["n"], "text": cap})
        return f'\n<figure><img src="{src}" alt=""><figcaption>{cap}</figcaption></figure>\n'

    text = re.sub(r"```mermaid\n(.*?)```", repl, raw, flags=re.S)
    return text, captions


def strip_h1(html: str) -> str:
    return re.sub(r"<h1[^>]*>.*?</h1>", "", html, count=1, flags=re.S)


def toc_html(tokens: list[dict], pages: dict[str, str] | None) -> str:
    rows = []
    for tok in tokens:
        if tok["level"] != 2 or tok["name"].lower() == "contents":
            continue
        page = (pages or {}).get(tok["id"], "")
        rows.append(
            f'<div class="toc-row"><span class="t">{tok["name"]}</span>'
            f'<span class="dots"></span><span class="p">{page}</span></div>'
        )
        for sub in tok.get("children", []):
            if sub["level"] > 3:
                continue
            spage = (pages or {}).get(sub["id"], "")
            rows.append(
                f'<div class="toc-row lvl3"><span class="t">{sub["name"]}</span>'
                f'<span class="dots"></span><span class="p">{spage}</span></div>'
            )
    return '<div class="toc"><h2>Contents</h2>' + "".join(rows) + "</div>"


def build_html(doc: dict, text: str, pages: dict[str, str] | None) -> tuple[Path, list]:
    md = markdown.Markdown(
        extensions=["tables", "fenced_code", "sane_lists", "toc", "attr_list"],
        extension_configs={"toc": {"permalink": False}},
    )
    body = strip_h1(md.convert(text))
    tokens = md.toc_tokens

    if doc["cover"]:
        head = COVER_HTML
        summary = body.split("---", 1)[1] if "---" in body[:1200] else body
        body = summary
    else:
        head = (
            f'<div class="titleblock"><h1>{doc["title"]}</h1>'
            f'<div class="sub">{doc["subtitle"]} · Farm-to-Market E-commerce Platform</div></div>'
        )
    toc = toc_html(tokens, pages) if doc["out"] != "Farm-to-Market-README" else ""
    html = f"""<!DOCTYPE html><html><head><meta charset="utf-8">
<title>{doc['title']} — {doc['subtitle']}</title><style>{CSS}</style></head>
<body>{head}{toc}<div class="content">{body}</div></body></html>"""
    out = BUILD / f"{doc['out']}.html"
    out.write_text(html, encoding="utf-8")
    return out, tokens


def print_pdf(html_path: Path, pdf_path: Path) -> None:
    profile = BUILD / "edge-profile"
    proc = subprocess.run(
        [
            str(EDGE), "--headless=new", "--disable-gpu", "--no-first-run",
            "--no-pdf-header-footer", "--run-all-compositor-stages-before-draw",
            "--virtual-time-budget=15000",
            f"--user-data-dir={profile}",
            f"--print-to-pdf={pdf_path}",
            html_path.as_uri(),
        ],
        capture_output=True, text=True, timeout=300,
    )
    if proc.returncode != 0 or not pdf_path.exists() or pdf_path.stat().st_size < 5000:
        raise RuntimeError(f"Edge PDF failed ({proc.returncode}): {proc.stderr[-800:]}")


def locate_toc_pages(pdf: Path, tokens: list[dict], toc_pages: int) -> dict[str, str]:
    document = fitz.open(pdf)
    pages = {}
    start = toc_pages
    for tok in tokens:
        targets = [tok] + [c for c in tok.get("children", []) if c["level"] <= 3]
        for item in targets:
            needle = re.sub(r"\s+", " ", item["name"]).strip()[:45]
            for pno in range(start, document.page_count):
                if document[pno].search_for(needle):
                    pages[item["id"]] = str(pno + 1)
                    break
    document.close()
    return pages


def stamp_footer(raw: Path, pdf: Path, doc: dict) -> None:
    document = fitz.open(raw)
    total = document.page_count
    for index in range(1, total):
        page = document[index]
        label = f"Farm-to-Market — {doc['subtitle']}"
        right = f"Page {index + 1} of {total}"
        y = page.rect.height - 32
        page.draw_line(fitz.Point(48, y - 10), fitz.Point(page.rect.width - 48, y - 10),
                       color=(0.72, 0.79, 0.75), width=0.5)
        page.insert_text(fitz.Point(48, y + 2), label, fontsize=7.5, fontname="helv",
                         color=(0.42, 0.46, 0.44))
        width = fitz.get_text_length(right, fontname="helv", fontsize=7.5)
        page.insert_text(fitz.Point(page.rect.width - 48 - width, y + 2), right,
                         fontsize=7.5, fontname="helv", color=(0.42, 0.46, 0.44))
    document.set_metadata({
        "title": f"{doc['title']} — {doc['subtitle']}",
        "author": "Farm-to-Market Project",
        "subject": "Web Services and SOA final project",
        "creator": "Farm-to-Market documentation pipeline",
    })
    saved = None
    for attempt in range(8):
        try:
            document.save(pdf, garbage=3, deflate=True, incremental=False)
            saved = pdf
            break
        except Exception:
            time.sleep(1)
    document.close()
    if saved == pdf:
        return

    pending = pdf.with_name(pdf.stem + "-new.pdf")
    document = fitz.open(raw)
    for attempt in range(8):
        try:
            document.save(pending, garbage=3, deflate=True, incremental=False)
            break
        except Exception:
            time.sleep(1)
    document.close()
    print(f"WARNING: {pdf.name} is locked by another program; wrote {pending.name}")


def convert(doc: dict) -> Path:
    text, _ = prepare_markdown(doc)
    html, tokens = build_html(doc, text, None)
    pdf = OUT / f"{doc['out']}.pdf"
    raw = BUILD / f"{doc['out']}-pass1.pdf"
    print_pdf(html, raw)

    has_toc = any(t["level"] == 2 for t in tokens) and doc["out"] != "Farm-to-Market-README"
    if has_toc:
        toc_pages = 2 if doc["cover"] else 1
        pages = locate_toc_pages(raw, tokens, toc_pages)
        html2, _ = build_html(doc, text, pages)
        raw = BUILD / f"{doc['out']}-pass2.pdf"
        print_pdf(html2, raw)

    stamp_footer(raw, pdf, doc)
    document = fitz.open(pdf)
    print(f"{pdf.name}: {document.page_count} pages, {pdf.stat().st_size // 1024} KB")
    document.close()
    return pdf


def main() -> None:
    wanted = set(sys.argv[1:])
    for doc in DOCS:
        if wanted and doc["out"] not in wanted and doc["src"] not in wanted:
            continue
        convert(doc)


if __name__ == "__main__":
    main()
