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


def table(tbl):
    rows = []
    for tr in tbl.findall(f"{W}tr"):
        cells = [text_of(tc).replace("|", "\\|") for tc in tr.findall(f"{W}tc")]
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
