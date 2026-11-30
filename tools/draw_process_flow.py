"""Draws the BSS setup process flow as a swimlane SVG, grouped by phase.

Rows are roles (swimlanes); columns are steps; a band on top names the phase of each group of columns.
Usage: python -I tools/draw_process_flow.py docs/diagrams/process-flow.svg
Edit PHASES / LANES / STEPS / EDGES and re-run. Wording matches docs/diagrams/process-flow.md.
"""
import sys
from html import escape

LANES = ["Admin", "Requester|(Admin or CDM)", "Business team|(CDM or Business)", "System", "Reviewer|(not the requester)", "Everyone"]

# Phase: (number, name, band colour, lane-tint colour)
PHASES = [
    ("01", "Start and load", "#1d4ed8", "#eff6ff"),
    ("02", "Benefit types and carriers", "#6d28d9", "#f5f3ff"),
    ("03", "Plan mapping", "#0369a1", "#f0f9ff"),
    ("04", "Plan-year setup", "#0f766e", "#f0fdfa"),
    ("05", "Review and approve", "#b45309", "#fffbeb"),
    ("06", "Activate", "#155e75", "#ecfeff"),
    ("✓", "Live", "#15803d", "#f0fdf4"),
]

# id: (phase index, lane index, kind, lines). Columns follow the order of this dict.
STEPS = {
    "p1a": (0, 0, "box", ["1.1 Open the", "renewal window", "(at most 3 months)"]),
    "p1b": (0, 1, "box", ["1.2 Create", "the setup"]),
    "p1c": (0, 3, "box", ["1.3 Read plans", "from BPL and", "check them"]),
    "p1d": (0, 3, "box", ["1.4 Sort each plan:", "new, continuing,", "renamed, going away"]),
    "p2a": (1, 2, "box", ["2.1 Benefit types:", "map, keep", "or create"]),
    "p2b": (1, 2, "box", ["2.2 Carriers:", "add, rename,", "remove unused"]),
    "p2g": (1, 3, "gate", ["Checks", "pass?"]),
    "p3a": (2, 2, "box", ["3.1 Assign carriers", "(many at once by", "BPL carrier)"]),
    "p3b": (2, 2, "box", ["3.2 Decide", "going-away plans:", "confirm or keep"]),
    "p3c": (2, 2, "box", ["3.3 Check base", "plans (one, many", "or by file)"]),
    "p3g": (2, 3, "gate", ["Checks", "pass?"]),
    "p4a": (3, 2, "box", ["4.1 Add the", "new plan year"]),
    "p4b": (3, 2, "box", ["4.2 Update rules", "and bundles", "(only changes)"]),
    "p4c": (3, 2, "box", ["4.3 Update defaults", "and supplements", "(only changes)"]),
    "p4g": (3, 3, "gate", ["Checks", "pass?"]),
    "p5a": (4, 3, "box", ["5.1 Run all checks", "and compare with", "last year"]),
    "p5b": (4, 4, "gate", ["5.2", "Approve?"]),
    "p6a": (5, 3, "box", ["6.1 Activate: all", "plans go live", "together"]),
    "p6b": (5, 3, "box", ["6.2 Reconcile", "and close"]),
    "live": (6, 5, "live", ["Live offering:", "plans, carriers,", "bundles (read only)"]),
}
COL = {k: i for i, k in enumerate(STEPS)}

# (from, to, label, kind) kind: "main" | "fix" (loop back inside a phase) | "return" (approval no)
EDGES = [
    ("p1a", "p1b", "", "main"), ("p1b", "p1c", "", "main"), ("p1c", "p1d", "", "main"), ("p1d", "p2a", "", "main"),
    ("p2a", "p2b", "", "main"), ("p2b", "p2g", "", "main"), ("p2g", "p3a", "yes", "main"),
    ("p3a", "p3b", "", "main"), ("p3b", "p3c", "", "main"), ("p3c", "p3g", "", "main"), ("p3g", "p4a", "yes", "main"),
    ("p4a", "p4b", "", "main"), ("p4b", "p4c", "", "main"), ("p4c", "p4g", "", "main"), ("p4g", "p5a", "yes", "main"),
    ("p5a", "p5b", "", "main"), ("p5b", "p6a", "yes", "main"), ("p6a", "p6b", "", "main"), ("p6b", "live", "", "main"),
    ("p2g", "p2a", "no: fix", "fix"), ("p3g", "p3a", "no: fix", "fix"), ("p4g", "p4a", "no: fix", "fix"),
    ("p5b", "p2a", "no: returned with a reason to phase 02, 03 or 04 (work kept)", "return"),
]

LANE_H, HEADER_W, COL_W, BOX_W, BOX_H, TOP, BAND_H = 124, 180, 150, 134, 76, 88, 46
FONT = "Segoe UI, Helvetica, Arial, sans-serif"
INK, MUTED, LINE, BACK = "#1f2937", "#6b7280", "#475569", "#b91c1c"


def centre(node):
    _, lane, *_ = STEPS[node]
    return HEADER_W + COL[node] * COL_W + COL_W / 2, TOP + BAND_H + lane * LANE_H + LANE_H / 2


def half(node):
    return (44, 34) if STEPS[node][2] == "gate" else (BOX_W / 2, BOX_H / 2)


def text_block(x, y, lines, size=12.5, weight="normal", color=INK, anchor="middle"):
    first = y - (len(lines) - 1) * 8
    return "".join(f'<text x="{x:.1f}" y="{first + i * 16:.1f}" text-anchor="{anchor}" dominant-baseline="middle" '
                   f'font-family="{FONT}" font-size="{size}" font-weight="{weight}" fill="{color}">{escape(t)}</text>'
                   for i, t in enumerate(lines))


def main(out):
    cols = len(STEPS)
    lanes_bottom = TOP + BAND_H + len(LANES) * LANE_H
    width, height = HEADER_W + cols * COL_W + 20, lanes_bottom + 90
    p = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}">',
         '<defs>'
         f'<marker id="a" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="{LINE}"/></marker>'
         f'<marker id="r" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="{BACK}"/></marker>'
         '</defs>',
         f'<rect width="{width}" height="{height}" fill="white"/>',
         f'<text x="16" y="34" font-family="{FONT}" font-size="23" font-weight="600" fill="{INK}">Yearly benefit plan setup: process flow</text>',
         f'<text x="16" y="58" font-family="{FONT}" font-size="13" fill="{MUTED}">One setup covers one exchange, one quarter and one plan year. Each phase ends only when its checks pass. New plans stay hidden until step 6.1.</text>']

    # lanes (rows) and their headers
    for i, lane in enumerate(LANES):
        y = TOP + BAND_H + i * LANE_H
        p.append(f'<rect x="10" y="{y}" width="{width - 20}" height="{LANE_H}" fill="white" stroke="#cbd5e1"/>')
    # phase tints, separators and bands
    for idx, (num, name, band, tint) in enumerate(PHASES):
        cols_in = [COL[k] for k, s in STEPS.items() if s[0] == idx]
        x0, x1 = HEADER_W + min(cols_in) * COL_W, HEADER_W + (max(cols_in) + 1) * COL_W
        p.append(f'<rect x="{x0}" y="{TOP + BAND_H}" width="{x1 - x0}" height="{len(LANES) * LANE_H}" fill="{tint}" opacity="0.9"/>')
        p.append(f'<rect x="{x0 + 2}" y="{TOP}" width="{x1 - x0 - 4}" height="{BAND_H - 6}" rx="8" fill="{band}"/>')
        label = f"{num}  {name}" if num != "✓" else f"✓  {name}"
        p.append(f'<text x="{(x0 + x1) / 2:.1f}" y="{TOP + (BAND_H - 6) / 2:.1f}" text-anchor="middle" dominant-baseline="middle" font-family="{FONT}" font-size="14" font-weight="600" fill="white">{escape(label)}</text>')
        if idx:
            p.append(f'<line x1="{x0}" y1="{TOP + BAND_H}" x2="{x0}" y2="{lanes_bottom}" stroke="#94a3b8" stroke-dasharray="3 4"/>')
    for i in range(1, len(LANES)):
        y = TOP + BAND_H + i * LANE_H
        p.append(f'<line x1="10" y1="{y}" x2="{width - 10}" y2="{y}" stroke="#cbd5e1"/>')
    for i, lane in enumerate(LANES):
        y = TOP + BAND_H + i * LANE_H
        p.append(f'<rect x="10" y="{y}" width="{HEADER_W - 20}" height="{LANE_H}" fill="#e2e8f0" stroke="#cbd5e1"/>')
        p.append(text_block(10 + (HEADER_W - 20) / 2, y + LANE_H / 2, lane.split("|"), size=12.5, weight="600"))

    # edges
    for a, b, label, kind in EDGES:
        (ax, ay), (bx, by) = centre(a), centre(b)
        (ahw, ahh), (bhw, bhh) = half(a), half(b)
        if kind == "main":
            if abs(ay - by) < 1:
                d = f"M{ax + ahw},{ay} L{bx - bhw},{by}"
                lx, ly = ax + ahw + 3, ay - 10
            else:
                y1 = ay + ahh if by > ay else ay - ahh
                d = f"M{ax},{y1} L{ax},{by} L{bx - bhw},{by}"
                lx, ly = ax + 6, (y1 + by) / 2
            p.append(f'<path d="{d}" fill="none" stroke="{LINE}" stroke-width="1.6" marker-end="url(#a)"/>')
            if label:
                p.append(f'<text x="{lx:.1f}" y="{ly:.1f}" font-family="{FONT}" font-size="12" font-weight="600" fill="#15803d">{escape(label)}</text>')
        elif kind == "fix":
            # gate (system lane) -> down a little, left to the first step's column, up into its bottom
            yb = ay + ahh + 22
            d = f"M{ax},{ay + ahh} L{ax},{yb} L{bx},{yb} L{bx},{by + bhh}"
            p.append(f'<path d="{d}" fill="none" stroke="{BACK}" stroke-width="1.3" stroke-dasharray="5 4" marker-end="url(#r)"/>')
            p.append(f'<text x="{(ax + bx) / 2:.1f}" y="{yb - 5}" text-anchor="middle" font-family="{FONT}" font-size="11.5" fill="{BACK}">{escape(label)}</text>')
        else:
            yb = lanes_bottom + 28
            d = f"M{ax},{ay + ahh} L{ax},{yb} L{bx},{yb} L{bx},{by + bhh}"
            p.append(f'<path d="{d}" fill="none" stroke="{BACK}" stroke-width="1.4" stroke-dasharray="7 4" marker-end="url(#r)"/>')
            p.append(f'<text x="{(ax + bx) / 2:.1f}" y="{yb - 6}" text-anchor="middle" font-family="{FONT}" font-size="11.5" fill="{BACK}">{escape(label)}</text>')

    # nodes
    for node, (phase, lane, kind, lines) in STEPS.items():
        x, y = centre(node)
        if kind == "gate":
            p.append(f'<polygon points="{x},{y - 34} {x + 44},{y} {x},{y + 34} {x - 44},{y}" fill="#fff7ed" stroke="#c2410c" stroke-width="1.4"/>')
            p.append(text_block(x, y, lines, size=12, weight="600"))
        else:
            fill, stroke = ("#dcfce7", "#15803d") if kind == "live" else ("white", PHASES[phase][2])
            p.append(f'<rect x="{x - BOX_W / 2}" y="{y - BOX_H / 2}" width="{BOX_W}" height="{BOX_H}" rx="9" fill="{fill}" stroke="{stroke}" stroke-width="1.5"/>')
            p.append(text_block(x, y, lines))

    # legend
    ly = lanes_bottom + 62
    p.append(f'<text x="16" y="{ly}" font-family="{FONT}" font-size="12.5" fill="{MUTED}">'
             'Legend:  rounded box = step ·  diamond = check or decision ·  red dashed arrow = goes back (work already done is kept) ·  '
             'renamed plans take their new names and confirmed going-away plans end on the last day of the current plan year, both at step 6.1</text>')
    p.append("</svg>")
    with open(out, "w", encoding="utf-8") as f:
        f.write("".join(p))
    print("written", out, f"{width}x{height}")


def main_vertical(out):
    """Portrait layout for documents: roles are columns, steps run top to bottom, phases are bands on the left."""
    LW, PB, VBOX_W, VBOX_H, ROW_H, HEAD_H, TOP_V = 150, 150, 132, 58, 82, 58, 86
    lanes = len(LANES)
    width = 16 + PB + lanes * LW + 16
    lanes_top = TOP_V + HEAD_H
    rows = len(STEPS)
    lanes_bottom = lanes_top + rows * ROW_H + 10
    height = lanes_bottom + 96
    x0 = 16 + PB

    def c(node):
        _, lane, *_ = STEPS[node]
        return x0 + lane * LW + LW / 2, lanes_top + COL[node] * ROW_H + ROW_H / 2

    def hv(node):
        return (40, 28) if STEPS[node][2] == "gate" else (VBOX_W / 2, VBOX_H / 2)

    def block(x, y, lines, size=12, weight="normal", color=INK, anchor="middle"):
        first = y - (len(lines) - 1) * 7.5
        return "".join(f'<text x="{x:.1f}" y="{first + i * 15:.1f}" text-anchor="{anchor}" dominant-baseline="middle" '
                       f'font-family="{FONT}" font-size="{size}" font-weight="{weight}" fill="{color}">{escape(t)}</text>'
                       for i, t in enumerate(lines))

    p = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}">',
         '<defs>'
         f'<marker id="a" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="{LINE}"/></marker>'
         f'<marker id="r" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="{BACK}"/></marker>'
         '</defs>',
         f'<rect width="{width}" height="{height}" fill="white"/>',
         f'<text x="16" y="34" font-family="{FONT}" font-size="22" font-weight="600" fill="{INK}">Yearly benefit plan setup: process flow</text>',
         f'<text x="16" y="56" font-family="{FONT}" font-size="12.5" fill="{MUTED}">One setup covers one exchange, one quarter and one plan year.</text>',
         f'<text x="16" y="74" font-family="{FONT}" font-size="12.5" fill="{MUTED}">Each phase ends only when its checks pass. New plans stay hidden until step 6.1.</text>']

    # phase bands (left) with matching row tints
    for idx, (num, name, band, tint) in enumerate(PHASES):
        rows_in = [COL[k] for k, s in STEPS.items() if s[0] == idx]
        y0, y1 = lanes_top + min(rows_in) * ROW_H, lanes_top + (max(rows_in) + 1) * ROW_H
        p.append(f'<rect x="{x0}" y="{y0}" width="{lanes * LW}" height="{y1 - y0}" fill="{tint}"/>')
        p.append(f'<rect x="16" y="{y0 + 2}" width="{PB - 8}" height="{y1 - y0 - 4}" rx="8" fill="{band}"/>')
        words = name.split(" ")
        lines = [num] + ([" ".join(words[:2]), " ".join(words[2:])] if len(words) > 2 else [name])
        p.append(block(16 + (PB - 8) / 2, (y0 + y1) / 2, [l for l in lines if l], size=13, weight="600", color="white"))
        if idx:
            p.append(f'<line x1="{x0}" y1="{y0}" x2="{x0 + lanes * LW}" y2="{y0}" stroke="#94a3b8" stroke-dasharray="3 4"/>')
    # lane columns and headers
    for i, lane in enumerate(LANES):
        x = x0 + i * LW
        p.append(f'<rect x="{x}" y="{lanes_top}" width="{LW}" height="{lanes_bottom - lanes_top}" fill="none" stroke="#cbd5e1"/>')
        p.append(f'<rect x="{x}" y="{TOP_V}" width="{LW}" height="{HEAD_H}" fill="#e2e8f0" stroke="#cbd5e1"/>')
        p.append(block(x + LW / 2, TOP_V + HEAD_H / 2, lane.split("|"), size=12, weight="600"))

    # edges
    for a, b, label, kind in EDGES:
        (ax, ay), (bx, by) = c(a), c(b)
        (ahw, ahh), (bhw, bhh) = hv(a), hv(b)
        if kind == "main":
            if abs(ax - bx) < 1:
                d = f"M{ax},{ay + ahh} L{bx},{by - bhh}"
                lx, ly = ax + 6, ay + ahh + 13
            else:
                ym = ay + ahh + (by - bhh - ay - ahh) / 2
                d = f"M{ax},{ay + ahh} L{ax},{ym} L{bx},{ym} L{bx},{by - bhh}"
                lx, ly = ax + 6, ym - 5
            p.append(f'<path d="{d}" fill="none" stroke="{LINE}" stroke-width="1.6" marker-end="url(#a)"/>')
            if label:
                p.append(f'<text x="{lx:.1f}" y="{ly:.1f}" font-family="{FONT}" font-size="11.5" font-weight="600" fill="#15803d">{escape(label)}</text>')
        elif kind == "fix":
            # gate -> left to the gap between the lanes, up to the first step of the phase, into its right side
            xm = bx + bhw + (LW - 2 * bhw) / 2
            d = f"M{ax - ahw},{ay} L{xm},{ay} L{xm},{by} L{bx + bhw},{by}"
            p.append(f'<path d="{d}" fill="none" stroke="{BACK}" stroke-width="1.3" stroke-dasharray="5 4" marker-end="url(#r)"/>')
            p.append(f'<text x="{xm + 4:.1f}" y="{(ay + by) / 2:.1f}" font-family="{FONT}" font-size="11" fill="{BACK}">{escape(label)}</text>')
        else:
            # approval "no": out to the right margin, up to the target row, left into the target
            xr = x0 + lanes * LW + 8
            d = f"M{ax + ahw},{ay} L{xr},{ay} L{xr},{by} L{bx + bhw},{by}"
            p.append(f'<path d="{d}" fill="none" stroke="{BACK}" stroke-width="1.4" stroke-dasharray="7 4" marker-end="url(#r)"/>')
            words = label.split(" to ")
            p.append(block(x0 + 4.5 * LW, by - 16, ["no: returned with a reason", "to phase 02, 03 or 04 (work kept)"], size=11, color=BACK))

    # nodes
    for node, (phase, lane, kind, lines) in STEPS.items():
        x, y = c(node)
        if kind == "gate":
            p.append(f'<polygon points="{x},{y - 28} {x + 40},{y} {x},{y + 28} {x - 40},{y}" fill="#fff7ed" stroke="#c2410c" stroke-width="1.4"/>')
            p.append(block(x, y, lines, size=11, weight="600"))
        else:
            fill, stroke = ("#dcfce7", "#15803d") if kind == "live" else ("white", PHASES[phase][2])
            p.append(f'<rect x="{x - VBOX_W / 2}" y="{y - VBOX_H / 2}" width="{VBOX_W}" height="{VBOX_H}" rx="9" fill="{fill}" stroke="{stroke}" stroke-width="1.5"/>')
            p.append(block(x, y, lines, size=11.5))

    ly = lanes_bottom + 30
    for i, t in enumerate(["Legend: rounded box = step · diamond = check or decision · red dashed arrow = goes back (work already done is kept).",
                           "At step 6.1 renamed plans take their new names and confirmed going-away plans end on the last day of the current plan year."]):
        p.append(f'<text x="16" y="{ly + i * 18}" font-family="{FONT}" font-size="11.5" fill="{MUTED}">{escape(t)}</text>')
    p.append("</svg>")
    with open(out, "w", encoding="utf-8") as f:
        f.write("".join(p))
    print("written", out, f"{width}x{height}")


# ---------------------------------------------------------------------------------------------
# Phase cards: the clean model for documents (no roles). One card per phase, top to bottom.
# ---------------------------------------------------------------------------------------------
CARDS = [
    # (number, name, band colour, steps, gate line or None)
    ("01", "Start and load", "#1d4ed8", [
        ("1.1", "Open the renewal window (at most three months)"),
        ("1.2", "Create the setup and enter the first day of the new plan year"),
        ("1.3", "Read the plans from BPL and check the whole response"),
        ("1.4", "Sort each plan: new, continuing, renamed or going away"),
    ], "New plans are added but stay hidden until activation"),
    ("02", "Benefit types and carriers", "#6d28d9", [
        ("2.1", "Benefit types: map a new one, keep it, or create a BSS type"),
        ("2.2", "Carriers: add an offering carrier, rename, or remove an unused one"),
    ], "CHECK"),
    ("03", "Plan mapping", "#0369a1", [
        ("3.1", "Assign an offering carrier to every new plan, many at once"),
        ("3.2", "Decide going-away plans: confirm, or keep with a reason"),
        ("3.3", "Check base plans: one at a time, for a selection, or by file"),
    ], "CHECK"),
    ("04", "Plan-year setup", "#0f766e", [
        ("4.1", "Add the new plan year"),
        ("4.2", "Update rules and bundles, only what changes"),
        ("4.3", "Update defaults and supplements, only what changes"),
    ], "CHECK"),
    ("05", "Review and approve", "#b45309", [
        ("5.1", "Run all checks and compare with last year and the latest quarter"),
        ("5.2", "A reviewer who did not create the setup approves it"),
    ], "DECISION"),
    ("06", "Activate", "#155e75", [
        ("6.1", "All new plans go live together; going-away plans end and new names apply"),
        ("6.2", "Reconcile with what was approved and close the setup"),
    ], None),
    ("✓", "Live", "#15803d", [
        ("", "Everyone can see the live plans, carriers, bundles and rules (read only)"),
    ], None),
]


def wrap(text, max_chars):
    """Split text into lines of at most max_chars characters, on spaces."""
    lines, cur = [], ""
    for word in text.split():
        if cur and len(cur) + 1 + len(word) > max_chars:
            lines.append(cur)
            cur = word
        else:
            cur = f"{cur} {word}".strip()
    return lines + [cur]


def main_cards(out):
    """Phase cards as a 3 x 2 grid of equal cards: 01 → 02 → 03, then down to 04 and back 04 → 05 → 06, then Live."""
    W, X, COLS, GX, GY, HEAD, LINE_H, FOOT, TOP = 1240, 40, 3, 64, 76, 42, 20, 50, 100
    CW = (W - 2 * X - (COLS - 1) * GX) / COLS
    chars = int((CW - 76) / 6.3)
    phases = [c for c in CARDS if c[0] != "✓"]
    live = next(c for c in CARDS if c[0] == "✓")
    gates = {"CHECK": ["Checks pass before the phase is completed;", "if not, the list shows what to fix."],
             "DECISION": ["Approved: continue to activation.", "Not approved: back with a reason."]}
    wrapped = [[(sid, wrap(text, chars)) for sid, text in c[3]] for c in phases]
    body = max(sum(len(ls) for _, ls in w) * LINE_H + (len(w) - 1) * 8 for w in wrapped)
    CH = HEAD + 18 + body + 14 + FOOT
    # snake order: top row left to right, bottom row right to left (04 sits under 03, 05 under 02)
    slots = [(0, 0), (1, 0), (2, 0), (2, 1), (1, 1), (0, 1)]
    pos = {c[0]: (X + col * (CW + GX), TOP + row * (CH + GY)) for c, (col, row) in zip(phases, slots)}
    live_y = TOP + 2 * CH + GY + 56
    LIVE_H = 64
    height = live_y + LIVE_H + 36
    p = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{height}" viewBox="0 0 {W} {height}">',
         '<defs>'
         f'<marker id="a" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="8" markerHeight="8" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="#64748b"/></marker>'
         f'<marker id="r" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="8" markerHeight="8" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="{BACK}"/></marker>'
         '<filter id="s" x="-5%" y="-5%" width="110%" height="120%"><feDropShadow dx="0" dy="1.5" stdDeviation="2" flood-color="#0f172a" flood-opacity="0.10"/></filter>'
         '</defs>',
         f'<rect width="{W}" height="{height}" fill="white"/>',
         f'<text x="{X}" y="44" font-family="{FONT}" font-size="26" font-weight="600" fill="{INK}">Yearly benefit plan setup</text>',
         f'<text x="{X}" y="72" font-family="{FONT}" font-size="14" fill="{MUTED}">One setup covers one exchange, one quarter and one plan year.</text>']

    def txt(x, y, s, size=13.5, weight="normal", fill=INK, style="normal"):
        return (f'<text x="{x:.1f}" y="{y:.1f}" dominant-baseline="middle" font-family="{FONT}" font-size="{size}" '
                f'font-weight="{weight}" font-style="{style}" fill="{fill}">{escape(s)}</text>')

    for (num, name, colour, steps, gate), lines in zip(phases, wrapped):
        x0, y0 = pos[num]
        p.append(f'<rect x="{x0:.1f}" y="{y0}" width="{CW:.1f}" height="{CH}" rx="12" fill="white" stroke="#e2e8f0" filter="url(#s)"/>')
        p.append(f'<path d="M{x0:.1f},{y0 + 12} a12,12 0 0 1 12,-12 h{CW - 24:.1f} a12,12 0 0 1 12,12 v{HEAD - 12} h-{CW:.1f} z" fill="{colour}"/>')
        p.append(txt(x0 + 18, y0 + HEAD / 2 + 1, num, 15.5, "700", "white"))
        p.append(txt(x0 + 56, y0 + HEAD / 2 + 1, name, 15.5, "600", "white"))
        ty = y0 + HEAD + 18 + LINE_H / 2
        for sid, ls in lines:
            p.append(txt(x0 + 18, ty, sid, 13, "600", colour))
            for line in ls:
                p.append(txt(x0 + 56, ty, line))
                ty += LINE_H
            ty += 8
        # footer: same place in every card
        fy = y0 + CH - FOOT
        if gate:
            p.append(f'<line x1="{x0 + 16:.1f}" y1="{fy}" x2="{x0 + CW - 16:.1f}" y2="{fy}" stroke="#eef2f7"/>')
        if gate in gates:
            a, b = gates[gate]
            if gate == "CHECK":
                p.append(txt(x0 + 18, fy + 16, "✓ " + a, 12.5, "600", "#15803d"))
                p.append(txt(x0 + 34, fy + 34, b, 12.5, "normal", MUTED))
            else:
                p.append(txt(x0 + 18, fy + 16, a, 12.5, "600", "#15803d"))
                p.append(txt(x0 + 18, fy + 34, b, 12.5, "600", BACK))
        elif gate:
            for k, line in enumerate(wrap(gate, chars + 6)[:2]):
                p.append(txt(x0 + 18, fy + 16 + k * 18, line, 12.5, "normal", MUTED, "italic"))

    def arrow(d, colour="#64748b", marker="a", dash=""):
        p.append(f'<path d="{d}" stroke="{colour}" stroke-width="2" fill="none"{dash} marker-end="url(#{marker})"/>')

    mid = TOP + CH / 2
    for a, b in [("01", "02"), ("02", "03")]:
        arrow(f"M{pos[a][0] + CW + 6:.1f},{mid} L{pos[b][0] - 6:.1f},{mid}")
    x03 = pos["03"][0] + CW / 2
    arrow(f"M{x03:.1f},{TOP + CH + 6} L{x03:.1f},{TOP + CH + GY - 6}")
    mid2 = TOP + CH + GY + CH / 2
    for a, b in [("04", "05"), ("05", "06")]:
        arrow(f"M{pos[a][0] - 6:.1f},{mid2} L{pos[b][0] + CW + 6:.1f},{mid2}")
    x06 = pos["06"][0] + CW / 2
    arrow(f"M{x06:.1f},{TOP + 2 * CH + GY + 6} L{x06:.1f},{live_y - 6}")
    # not approved: from 05 straight up to 02 (back to 02, 03 or 04)
    xb = pos["05"][0] + CW / 2
    arrow(f"M{xb:.1f},{TOP + CH + GY - 4} L{xb:.1f},{TOP + CH + 8}", BACK, "r", ' stroke-dasharray="7 5"')
    p.append(txt(xb + 12, TOP + CH + GY / 2 - 9, "Not approved: back to 02, 03 or 04", 12.5, "600", BACK))
    p.append(txt(xb + 12, TOP + CH + GY / 2 + 9, "(work is kept)", 12.5, "normal", BACK))
    # live band
    num, name, colour, steps, _ = live
    lw = W - 2 * X
    p.append(f'<rect x="{X}" y="{live_y}" width="{lw}" height="{LIVE_H}" rx="12" fill="{colour}" filter="url(#s)"/>')
    p.append(txt(X + 20, live_y + LIVE_H / 2, f"{num}  {name}", 17, "700", "white"))
    p.append(txt(X + 120, live_y + LIVE_H / 2, steps[0][1], 14, "normal", "white"))
    p.append("</svg>")
    with open(out, "w", encoding="utf-8") as f:
        f.write("".join(p))
    print("written", out, f"{W}x{height}")


if __name__ == "__main__":
    mode = sys.argv[2] if len(sys.argv) > 2 else ""
    if mode == "--vertical":
        main_vertical(sys.argv[1])
    elif mode == "--cards":
        main_cards(sys.argv[1])
    else:
        main(sys.argv[1])
