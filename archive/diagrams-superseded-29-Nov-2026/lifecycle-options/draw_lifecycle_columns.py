"""Benefit Plan Lifecycle, option C: phases as columns (left to right), steps stacked top to bottom inside each phase.
Same house style and same content as tools/draw_lifecycle_house.py (steps from tools/draw_lifecycle.py).

Usage: python -I tools/draw_lifecycle_columns.py docs/diagrams/benefit-plan-lifecycle-columns.svg
"""
import os
import sys
import textwrap

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from draw_house_diagrams import BLACK, GREY, INK, INT_FILL, INT_LINE, NEW_FILL, NEW_LINE, RED, arrow, legend, region, svg, text, title_bar  # noqa: E402
from draw_lifecycle import PHASES  # noqa: E402
from draw_lifecycle_house import diamond, exc_marker, step_box, step_no  # noqa: E402

W, X0, COL_GAP = 1720, 20, 34
COL_W = (W - 2 * X0 - 5 * COL_GAP) / 6
TOP = 110                      # top of the phase columns
HEAD = 58                      # phase label area inside a column
BOX_H, V_GAP = 84, 34
PAIR_H = 100


def small_box(x, y, w, h, title, sub, stroke=BLACK):
    """Narrow Yes / No box: title and lines wrapped to the box width."""
    chars = int((w - 10) / 6.1)
    rows = [(r, "bold") for r in textwrap.wrap(title, chars)] + [(r, "normal") for r in textwrap.wrap(" ".join(sub), chars)]
    out = f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h}" fill="white" stroke="{stroke}" stroke-width="1.5"/>'
    y0 = y + h / 2 - (len(rows) - 1) * 7.5
    for i, (r, weight) in enumerate(rows):
        out += text(x + w / 2, y0 + i * 15, r, 11.5, weight, INK, "middle")
    return out


def column(num, name, steps, items, x):
    """Draw one phase column; returns (svg parts, bottom y of its content)."""
    b = []
    cx = x + COL_W / 2
    bw = COL_W - 36
    bx = x + 18
    y = TOP + HEAD + 14
    prev_bottom = None
    n = 0
    major = int(num)
    for it in items:
        kind = it[0]
        if kind == "card":
            _, _ico, t, sub, pill, exc, _w = it
            n += 1
            if prev_bottom:
                b.append(arrow([(cx, prev_bottom), (cx, y - 2)], "black"))
            label = None if (num == "06" and t == "Live offering") else f"{major}.{n}"
            b.append(step_box(bx, y + BOX_H / 2, bw, BOX_H, label, t, sub, pill, exc))
            prev_bottom = y + BOX_H
            y += BOX_H + V_GAP
        elif kind == "branch":
            _, q, yes, no = it
            n += 1
            if prev_bottom:
                b.append(arrow([(cx, prev_bottom), (cx, y - 2)], "black"))
            dh = 78
            b.append(diamond(cx, y + dh / 2, bw * 0.72, dh, q))
            b.append(step_no(cx - bw * 0.36 + 6, y + 10, f"{major}.{n}"))
            py = y + dh + 30
            pw = (bw - 14) / 2
            for k, (card, lab) in enumerate([(yes, "Yes"), (no, "No")]):
                px = bx + k * (pw + 14)
                b.append(arrow([(cx + (-1 if k == 0 else 1) * 22, y + dh - 8), (px + pw / 2, py - 2)], "black", lab, (px + pw / 2 + (-18 if k == 0 else 18), py - 16), fs=11))
                b.append(small_box(px, py, pw, PAIR_H, card[1], card[2]))
            # join both answers back into one line
            jy = py + PAIR_H + 14
            b.append(f'<path d="M{bx + pw / 2:.1f},{py + PAIR_H} V{jy} H{bx + pw + 14 + pw / 2:.1f} V{py + PAIR_H}" fill="none" stroke="{BLACK}" stroke-width="1.8"/>')
            prev_bottom = jy
            y = jy + V_GAP
        elif kind == "approve":
            n += 1
            b.append(arrow([(cx, prev_bottom), (cx, y - 2)], "black"))
            dh = 96
            b.append(diamond(cx, y + dh / 2, bw * 0.8, dh, ["Approve?"], "not the requester"))
            b.append(step_no(cx - bw * 0.4 + 8, y + 12, f"{major}.{n}"))
            py = y + dh + 30
            pw = (bw - 14) / 2
            yes_x, no_x = bx, bx + pw + 14
            b.append(arrow([(cx - 22, y + dh - 8), (yes_x + pw / 2, py - 2)], "black", "Yes", (yes_x + pw / 2 - 18, py - 16), fs=11))
            b.append(small_box(yes_x, py, pw, 70, "Continue to Phase 06", []))
            b.append(arrow([(cx + 22, y + dh - 8), (no_x + pw / 2, py - 2)], "red", "No", (no_x + pw / 2 + 18, py - 16), dash=True, fs=11))
            b.append(small_box(no_x, py, pw, 70, "Returned with a reason", ["to phase 02, 03 or 04"], RED))
            b.append(exc_marker(no_x + pw, py, "E3"))
            prev_bottom = py + 70
            y = py + 70 + V_GAP
    return b, y - V_GAP


def main(out):
    b = [title_bar(W, "Benefit Plan Lifecycle",
                   "Six phases from left to right; inside each phase the steps run from top to bottom")]
    cols, bottoms = [], []
    for i, (num, title, steps, *_rest) in enumerate(PHASES):
        items = _rest[-1]
        x = X0 + i * (COL_W + COL_GAP)
        parts, bottom = column(num, title, steps, items, x)
        cols.append((num, title, steps, x, parts))
        bottoms.append(bottom)
    col_h = max(bottoms) - TOP + 24
    for i, (num, title, steps, x, parts) in enumerate(cols):
        name = " ".join(title).capitalize()
        b.append(region(x, TOP, COL_W, col_h, "", pos="tl"))
        b.append(text(x + COL_W / 2, TOP + 22, f"Phase {num}", 15, "bold", INK, "middle"))
        b.append(text(x + COL_W / 2, TOP + 42, f"{name}", 13, "normal", INK, "middle"))
        b.append(f'<line x1="{x + 14:.1f}" y1="{TOP + HEAD}" x2="{x + COL_W - 14:.1f}" y2="{TOP + HEAD}" stroke="#bdbdbd" stroke-dasharray="4 4"/>')
        b.extend(parts)
        if i < 5:
            b.append(arrow([(x + COL_W + 2, TOP + 30), (x + COL_W + COL_GAP - 2, TOP + 30)], "black"))

    # exception handling panel and legend (same as the row version)
    ey, eh, lw = TOP + col_h + 36, 220, 300
    pw = W - 2 * X0 - lw - 30
    b.append(f'<rect x="{X0}" y="{ey}" width="{pw}" height="{eh}" fill="white" stroke="{BLACK}" stroke-width="1.2"/>')
    b.append(text(X0 + 16, ey + 24, "Exception handling – controlled retry", 15, "bold"))
    exc = [("E1", "BPL can't be read or is invalid"), ("E2", "A check fails: fix the data and check again"),
           ("E3", "Approval returned with a reason"), ("E4", "Activation fails: everything rolls back")]
    for i, (code, label) in enumerate(exc):
        cx = X0 + 32 + (i % 2) * (pw / 2)
        yy = ey + 60 + (i // 2) * 32
        b.append(exc_marker(cx, yy, code))
        b.append(text(cx + 22, yy + 1, label, 13))
    cx = X0 + 20
    chain = ["Status: Failed", "Nothing changes", "Admin retries", "Back to the same step"]
    for i, s in enumerate(chain):
        w = len(s) * 7 + 24
        fill, stroke = (INT_FILL, INT_LINE) if i == 0 else ("white", BLACK)
        b.append(f'<rect x="{cx:.1f}" y="{ey + 122}" width="{w:.1f}" height="28" fill="{fill}" stroke="{stroke}" stroke-width="1.2"/>')
        b.append(text(cx + w / 2, ey + 137, s, 12.5, "normal", INK, "middle"))
        if i < len(chain) - 1:
            b.append(arrow([(cx + w, ey + 136), (cx + w + 26, ey + 136)], "red"))
        cx += w + 28
    b.append(text(X0 + 16, ey + 174, "Also: an Admin can re-pull when BPL changes after loading (work on unchanged plans is kept), "
                                     "or cancel before activation (new plans are removed; they were never visible).", 12, "normal", GREY))
    lx = W - X0 - lw
    b.append(legend(lx, ey, [("line", "black", "Flow to the next step"), ("line", "red-dash", "Returned"),
                                  ("num", ("1.1", INT_FILL, INK), "Step number"), ("fill", (NEW_FILL, NEW_LINE), "Bulk: many plans at once"),
                                  ("fill", (INT_FILL, INT_LINE), "Setup status"), ("num", ("E", RED, "white"), "Exception path (E1–E4)")], "", lw)
             .replace('font-size="13" font-weight="bold" fill="#1f1f1f" text-anchor="middle" dominant-baseline="middle">1.1',
                      'font-size="11.5" font-weight="bold" fill="#1f1f1f" text-anchor="middle" dominant-baseline="middle">1.1'))
    height = ey + eh + 30
    with open(out, "w", encoding="utf-8") as f:
        f.write(svg(W, height, b))
    print("written", out, f"{W}x{height}")


if __name__ == "__main__":
    main(sys.argv[1])
