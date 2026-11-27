"""Render the project Markdown documents as Word deliverables."""
from __future__ import annotations

import hashlib
import re
import sys
from datetime import datetime
from pathlib import Path

from docx import Document
from docx.enum.style import WD_STYLE_TYPE
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK, WD_TAB_ALIGNMENT, WD_TAB_LEADER
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Inches, Pt, RGBColor

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
DIAG = ROOT / "docs" / "diagrams"
OUT = ROOT / "deliverables"

DOCS = [
    {"src": "README.md", "out": "Farm-to-Market-README", "toc": False},
    {"src": "docs/architecture.md", "out": "Farm-to-Market-Architecture", "toc": True},
    {"src": "docs/database-design.md", "out": "Farm-to-Market-Database-Design", "toc": True},
    {"src": "docs/technical-report.md", "out": "Farm-to-Market-Technical-Report", "toc": True,
     "toc_levels": 1},
]

BODY_FONT = "Calibri"
CODE_FONT = "Consolas"
ACCENT = RGBColor(0x1F, 0x4D, 0x3D)
MUTED = RGBColor(0x59, 0x59, 0x59)

INLINE = re.compile(r"(\*\*[^*]+\*\*|`[^`]+`|\[[^\]]+\]\([^)]+\)|\*[^*]+\*)")


def shade(element, color: str) -> None:
    pr = element.get_or_add_pPr() if hasattr(element, "get_or_add_pPr") else element
    props = pr.find(qn("w:shd"))
    if props is None:
        props = OxmlElement("w:shd")
        pr.append(props)
    props.set(qn("w:val"), "clear")
    props.set(qn("w:color"), "auto")
    props.set(qn("w:fill"), color)


def cell_shade(cell, color: str) -> None:
    props = OxmlElement("w:shd")
    props.set(qn("w:val"), "clear")
    props.set(qn("w:color"), "auto")
    props.set(qn("w:fill"), color)
    cell._tc.get_or_add_tcPr().append(props)


def add_runs(paragraph, text: str, size: float | None = None, bold: bool = False) -> None:
    for part in INLINE.split(text):
        if not part:
            continue
        if part.startswith("**") and part.endswith("**"):
            run = paragraph.add_run(part[2:-2])
            run.bold = True
        elif part.startswith("`") and part.endswith("`"):
            run = paragraph.add_run(part[1:-1])
            run.font.name = CODE_FONT
            run.font.size = Pt((size or 10) - 1)
            shade(run._element, "F2F2F2")
        elif part.startswith("[") and "](" in part:
            label = part[1:part.index("](")]
            run = paragraph.add_run(label)
        elif part.startswith("*") and part.endswith("*"):
            run = paragraph.add_run(part[1:-1])
            run.italic = True
        else:
            run = paragraph.add_run(part)
        if size:
            run.font.size = Pt(size)
        if bold:
            run.bold = True


def add_toc(document: Document, levels: int = 2) -> None:
    paragraph = document.add_paragraph()
    run = paragraph.add_run()
    begin = OxmlElement("w:fldChar")
    begin.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = f'TOC \\o "1-{levels}" \\h \\z \\u'
    separate = OxmlElement("w:fldChar")
    separate.set(qn("w:fldCharType"), "separate")
    placeholder = OxmlElement("w:t")
    placeholder.text = "Right-click and choose Update Field to build the contents."
    end = OxmlElement("w:fldChar")
    end.set(qn("w:fldCharType"), "end")
    run._r.append(begin)
    run._r.append(instr)
    run._r.append(separate)
    run._r.append(placeholder)
    run._r.append(end)


def add_code(document: Document, source: str) -> None:
    paragraph = document.add_paragraph()
    paragraph.paragraph_format.space_before = Pt(4)
    paragraph.paragraph_format.space_after = Pt(6)
    paragraph.paragraph_format.left_indent = Inches(0.12)
    shade(paragraph._p, "F5F6F5")
    lines = source.rstrip("\n").split("\n")
    for index, line in enumerate(lines):
        run = paragraph.add_run(line)
        run.font.name = CODE_FONT
        run.font.size = Pt(8.5)
        if index < len(lines) - 1:
            run.add_break(WD_BREAK.LINE)


def add_mermaid(document: Document, source: str) -> None:
    digest = hashlib.sha1(source.encode("utf-8")).hexdigest()[:16]
    png = DIAG / f"{digest}.png"
    if not png.exists():
        print(f"  missing diagram {digest}.png")
        return
    width_px, height_px = Image.open(png).size
    width, height = 6.2, 6.2 * height_px / width_px
    if height > 7.6:
        height, width = 7.6, 7.6 * width_px / height_px
    paragraph = document.add_paragraph()
    paragraph.alignment = WD_ALIGN_PARAGRAPH.CENTER
    paragraph.paragraph_format.space_before = Pt(4)
    paragraph.paragraph_format.space_after = Pt(8)
    paragraph.paragraph_format.keep_together = True
    paragraph.add_run().add_picture(str(png), width=Inches(width), height=Inches(height))


def add_table(document: Document, rows: list[str]) -> None:
    cells = [[cell.strip() for cell in row.strip().strip("|").split("|")] for row in rows]
    header, body = cells[0], cells[2:]
    width = len(header)
    table = document.add_table(rows=1, cols=width)
    table.style = "Table Grid"
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = True
    for index, text in enumerate(header):
        cell = table.rows[0].cells[index]
        cell.text = ""
        add_runs(cell.paragraphs[0], text, size=9, bold=True)
        cell_shade(cell, "E8EDEA")
    repeat = OxmlElement("w:tblHeader")
    repeat.set(qn("w:val"), "true")
    table.rows[0]._tr.get_or_add_trPr().append(repeat)
    for row in body:
        line = table.add_row()
        for index in range(width):
            text = row[index] if index < len(row) else ""
            cell = line.cells[index]
            cell.text = ""
            add_runs(cell.paragraphs[0], text, size=9)
    for line in table.rows:
        no_split = OxmlElement("w:cantSplit")
        no_split.set(qn("w:val"), "true")
        line._tr.get_or_add_trPr().append(no_split)
    document.add_paragraph().paragraph_format.space_after = Pt(2)


def add_rule(document: Document) -> None:
    paragraph = document.add_paragraph()
    paragraph.paragraph_format.space_before = Pt(2)
    paragraph.paragraph_format.space_after = Pt(8)
    props = OxmlElement("w:pBdr")
    bottom = OxmlElement("w:bottom")
    bottom.set(qn("w:val"), "single")
    bottom.set(qn("w:sz"), "6")
    bottom.set(qn("w:space"), "1")
    bottom.set(qn("w:color"), "C9D3CE")
    props.append(bottom)
    paragraph._p.get_or_add_pPr().append(props)


def setup(document: Document) -> None:
    section = document.sections[0]
    section.page_width = Inches(8.27)
    section.page_height = Inches(11.69)
    for attr in ("top_margin", "bottom_margin"):
        setattr(section, attr, Inches(0.85))
    for attr in ("left_margin", "right_margin"):
        setattr(section, attr, Inches(0.85))
    normal = document.styles["Normal"]
    normal.font.name = BODY_FONT
    normal.font.size = Pt(10.5)
    normal.element.rPr.rFonts.set(qn("w:eastAsia"), BODY_FONT)
    normal.paragraph_format.space_after = Pt(6)
    normal.paragraph_format.line_spacing = 1.15
    for name, size, color in (("Heading 1", 16, ACCENT), ("Heading 2", 12.5, ACCENT),
                              ("Heading 3", 11, ACCENT)):
        style = document.styles[name]
        style.font.name = BODY_FONT
        style.font.size = Pt(size)
        style.font.bold = True
        style.font.color.rgb = color
        style.paragraph_format.space_before = Pt(14 if name == "Heading 1" else 10)
        style.paragraph_format.space_after = Pt(6)
        style.paragraph_format.keep_with_next = True

    footer = section.footer.paragraphs[0]
    footer.alignment = WD_ALIGN_PARAGRAPH.CENTER
    footer.add_run("Farm-to-Market Platform  ·  November 2026").font.size = Pt(8)
    for run in footer.runs:
        run.font.color.rgb = MUTED


def build(doc: dict) -> Path:
    text = (ROOT / doc["src"]).read_text(encoding="utf-8")
    title_match = re.search(r"^#\s+(.*)$", text, flags=re.M)
    title = title_match.group(1).strip() if title_match else doc["out"]
    if title_match:
        text = text[:title_match.start()] + text[title_match.end():]
    body: list[str] = []
    in_fence = False
    fence: list[str] = []
    fence_lang = ""

    document = Document()
    setup(document)

    heading = document.add_paragraph()
    heading.paragraph_format.space_before = Pt(30)
    heading.paragraph_format.space_after = Pt(4)
    run = heading.add_run(title)
    run.font.size = Pt(23)
    run.font.bold = True
    run.font.name = BODY_FONT
    run.font.color.rgb = ACCENT
    tagline = document.add_paragraph()
    tagline.paragraph_format.space_after = Pt(2)
    tag_run = tagline.add_run("Web Services & Service-Oriented Architecture · Final Project · November 2026")
    tag_run.font.size = Pt(9.5)
    tag_run.font.color.rgb = MUTED
    add_rule(document)
    if doc["toc"]:
        add_toc(document, doc.get("toc_levels", 2))
    started = not doc["toc"]

    def ensure_start(paragraph) -> None:
        nonlocal started
        if not started:
            paragraph.paragraph_format.page_break_before = True
            started = True

    def flush_fence() -> None:
        nonlocal fence, fence_lang
        source = "\n".join(fence)
        if fence_lang == "mermaid":
            add_mermaid(document, source)
        else:
            add_code(document, source)
        fence, fence_lang = [], ""

    def flush_paragraph(lines: list[str]) -> None:
        if not lines:
            return
        joined = " ".join(line.strip() for line in lines)
        paragraph = document.add_paragraph()
        ensure_start(paragraph)
        add_runs(paragraph, joined)

    paragraph_lines: list[str] = []
    table_rows: list[str] = []
    list_item = ""

    def flush_all() -> None:
        nonlocal list_item
        flush_paragraph(paragraph_lines)
        paragraph_lines.clear()
        if list_item:
            emit_list(list_item)
            list_item = ""

    def emit_list(item: str) -> None:
        match = re.match(r"^(\s*)([-*]|\d+\.)\s+(.*)$", item)
        if not match:
            return
        indent, marker, content = match.groups()
        level = len(indent) // 2
        if marker in ("-", "*"):
            style = "List Bullet" if level == 0 else "List Bullet 2"
        else:
            style = "List Number" if level == 0 else "List Number 2"
        paragraph = document.add_paragraph(style=style)
        paragraph.paragraph_format.space_after = Pt(2)
        ensure_start(paragraph)
        add_runs(paragraph, content)

    for raw in text.split("\n"):
        line = raw.rstrip()
        if in_fence:
            if line.startswith("```"):
                in_fence = False
                flush_fence()
            else:
                fence.append(raw)
            continue
        if line.startswith("```"):
            flush_all()
            if table_rows:
                add_table(document, table_rows)
                table_rows = []
            in_fence = True
            fence_lang = line[3:].strip()
            continue
        if line.startswith("|") and line.endswith("|"):
            flush_all()
            table_rows.append(line)
            continue
        if table_rows:
            add_table(document, table_rows)
            table_rows = []
        heading = re.match(r"^(#{1,3})\s+(.*)$", line)
        if heading:
            flush_all()
            level, heading_text = len(heading.group(1)), heading.group(2).strip()
            word_level = 1 if level <= 2 else 2
            paragraph = document.add_paragraph(heading_text, style=f"Heading {word_level}")
            ensure_start(paragraph)
            continue
        if line.strip() == "---":
            flush_all()
            add_rule(document)
            continue
        if line.startswith(">"):
            flush_all()
            paragraph = document.add_paragraph()
            paragraph.paragraph_format.left_indent = Inches(0.25)
            paragraph.paragraph_format.space_after = Pt(4)
            run = paragraph.add_run(line.lstrip("> ").strip())
            run.italic = True
            run.font.size = Pt(9.5)
            run.font.color.rgb = MUTED
            continue
        if re.match(r"^\s*([-*]|\d+\.)\s+", line):
            if list_item:
                emit_list(list_item)
            list_item = line
            continue
        if list_item and line.startswith(("  ", "\t")):
            list_item += " " + line.strip()
            continue
        if list_item:
            emit_list(list_item)
            list_item = ""
        if not line.strip():
            flush_paragraph(paragraph_lines)
            paragraph_lines.clear()
            continue
        paragraph_lines.append(line)

    flush_all()
    if table_rows:
        add_table(document, table_rows)
    if in_fence:
        flush_fence()

    document.core_properties.title = title
    document.core_properties.author = "Farm-to-Market Platform"
    document.core_properties.created = datetime(2026, 11, 27, 9, 0)

    target = OUT / f"{doc['out']}.docx"
    document.save(target)
    print(f"{target.name}: built")
    return target


def main() -> None:
    wanted = set(sys.argv[1:])
    OUT.mkdir(exist_ok=True)
    for doc in DOCS:
        if wanted and doc["out"] not in wanted and doc["src"] not in wanted:
            continue
        build(doc)


if __name__ == "__main__":
    main()
