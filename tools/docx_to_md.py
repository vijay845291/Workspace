"""Convert Word documents to Markdown so agents can read them (standard library only).

Usage: python -I tools/docx_to_md.py <file.docx|folder> [out_dir]
Writes <out_dir>/<name>.md (default out_dir: docs/text). Output is generated: never edit it, regenerate it.
"""
import sys
import zipfile
import xml.etree.ElementTree as ET
from pathlib import Path

W = "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}"


def text_of(node):
    parts = []
    for el in node.iter():
        if el.tag == W + "t" and el.text:
            parts.append(el.text)
        elif el.tag == W + "tab":
            parts.append(" ")
        elif el.tag in (W + "br", W + "cr"):
            parts.append(" ")
    return "".join(parts).strip()


def paragraph(p):
    text = text_of(p)
    if not text:
        return ""
    style = p.find(f"{W}pPr/{W}pStyle")
    name = style.get(W + "val", "") if style is not None else ""
    lowered = name.lower()
    if lowered.startswith("heading") and lowered[7:].isdigit():
        return "#" * min(int(lowered[7:]), 6) + " " + text
    if lowered == "title":
        return "# " + text
    if p.find(f"{W}pPr/{W}numPr") is not None or "list" in lowered:
        return "- " + text
    return text


# Per document: numId -> number format of its first level, and the running count of each numbered list.
NUM_FORMATS = {}
NUM_COUNTS = {}


def cell_text(tc):
    """A cell's paragraphs on one Markdown line, separated by <br>; numbered paragraphs keep their number."""
    lines = []
    for p in tc.findall(f"{W}p"):
        text = text_of(p)
        if not text:
            continue
        num = p.find(f"{W}pPr/{W}numPr/{W}numId")
        if num is not None:
            nid = num.get(W + "val")
            if NUM_FORMATS.get(nid) == "decimal":
                NUM_COUNTS[nid] = NUM_COUNTS.get(nid, 0) + 1
                text = f"{NUM_COUNTS[nid]}. {text}"
            else:
                text = "• " + text
        lines.append(text)
    return "<br>".join(lines).replace("|", "\\|")


def read_num_formats(z):
    NUM_FORMATS.clear()
    NUM_COUNTS.clear()
    if "word/numbering.xml" not in z.namelist():
        return
    numbering = ET.fromstring(z.read("word/numbering.xml"))
    abstract = {}
    for a in numbering.findall(f"{W}abstractNum"):
        fmt = a.find(f"{W}lvl/{W}numFmt")
        abstract[a.get(W + "abstractNumId")] = fmt.get(W + "val") if fmt is not None else ""
    for n in numbering.findall(f"{W}num"):
        ref = n.find(f"{W}abstractNumId")
        NUM_FORMATS[n.get(W + "numId")] = abstract.get(ref.get(W + "val"), "") if ref is not None else ""


def table(tbl):
    rows = []
    for tr in tbl.findall(f"{W}tr"):
        cells = [cell_text(tc) for tc in tr.findall(f"{W}tc")]
        rows.append(cells)
    if not rows:
        return ""
    width = max(len(r) for r in rows)
    rows = [r + [""] * (width - len(r)) for r in rows]
    out = ["| " + " | ".join(rows[0]) + " |", "|" + "---|" * width]
    out += ["| " + " | ".join(r) + " |" for r in rows[1:]]
    return "\n".join(out)


def convert(src: Path, out_dir: Path):
    with zipfile.ZipFile(src) as z:
        root = ET.fromstring(z.read("word/document.xml"))
        read_num_formats(z)
    body = root.find(W + "body")
    blocks = []
    for child in body:
        if child.tag == W + "p":
            blocks.append(paragraph(child))
        elif child.tag == W + "tbl":
            blocks.append(table(child))
    header = f"<!-- Generated from {src.name} by tools/docx_to_md.py. Do not edit; edit the Word file and regenerate. -->"
    md = header + "\n\n" + "\n\n".join(b for b in blocks if b) + "\n"
    out_dir.mkdir(parents=True, exist_ok=True)
    target = out_dir / (src.stem + ".md")
    target.write_text(md, encoding="utf-8")
    return target, md.count("\n")


def main():
    src = Path(sys.argv[1])
    out_dir = Path(sys.argv[2]) if len(sys.argv) > 2 else Path("docs/text")
    # Skip Word's lock files (~$name.docx), which exist while a document is open in Word.
    files = sorted(f for f in src.glob("*.docx") if not f.name.startswith("~$")) if src.is_dir() else [src]
    for f in files:
        target, lines = convert(f, out_dir)
        print(f"{target}  ({lines} lines)")


if __name__ == "__main__":
    main()
