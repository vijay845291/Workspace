"""Benefit Plan Lifecycle in the TriNet house style of the E2E and TDD diagrams (tools/draw_house_diagrams.py):
grey title bar, grey dashed regions (one per phase), white boxes with dark borders, yellow numbered step circles
and yellow status boxes, blue "Bulk" tags, red exception markers, black flow arrows, a red dashed return arrow,
and a key box.

The steps come from tools/draw_lifecycle.py (PHASES), so both versions always show the same content.

Usage: python -I tools/draw_lifecycle_house.py docs/diagrams/benefit-plan-lifecycle-house.svg
       python -I tools/draw_lifecycle_house.py <file>.svg --highlight   (option not in use; sample in archive/diagrams-superseded-29-Nov-2026/lifecycle-options)
       (--highlight draws each phase heading as a light-blue band with a dark phase-number tab)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from draw_house_diagrams import (BLACK, GREY, INK, INT_FILL, INT_LINE, NEW_FILL, NEW_LINE, RED, arrow, circle_no,  # noqa: E402
                                 legend, lines, region, svg, text, title_bar)
from draw_lifecycle import NEXT, PHASES  # noqa: E402

W = 1720
X0 = 20
CONTENT_X0 = X0 + 36
END_X = W - X0 - 118          # where the arrow to the next phase ends
CONTENT_X1 = END_X - 40       # right edge of the last step
CARD_H, BRANCH_CARD_H = 92, 66
MIN_GAP, CARD_MAX, BRANCH_CARD_MAX = 36, 230, 220
DIAMOND_W, DIAMOND_H, APPROVE_W = 140, 88, 150


def step_box(x, cy, w, h, num, title, sub, pill=None, exc=None):
    """White box, bold title and plain lines centred; yellow step number top-left; status / Bulk tag below; red exception marker top-right."""
    y = cy - h / 2
    out = f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h}" fill="white" stroke="{BLACK}" stroke-width="1.5"/>'
    rows = [title] + sub
    ty = cy - (12 if pill else 0)
    out += lines(x + w / 2, ty, rows, 13, "bold")
    if pill:
        label, colour = pill
        py = ty + len(rows) * 13 * 1.3 / 2 + 8
        if colour == "#e5e7eb":  # a note, not a status
            out += text(x + w / 2, py + 10.5, label, 11.5, "normal", GREY, "middle", italic=True)
        else:
            bulk = label == "Bulk"
            fill, stroke = (NEW_FILL, NEW_LINE) if bulk else (INT_FILL, INT_LINE)
            shown = label if bulk else f"Status: {label}"
            pw = len(shown) * 6.6 + 16
            out += f'<rect x="{x + w / 2 - pw / 2:.1f}" y="{py:.1f}" width="{pw:.1f}" height="20" fill="{fill}" stroke="{stroke}"/>'
            out += text(x + w / 2, py + 10.5, shown, 11.5, "normal", INK, "middle")
    if num:
        out += step_no(x, y, num)
    if exc:
        out += exc_marker(x + w, y, exc)
    return out


def step_no(x, y, num):
    return circle_no(x, y, num, INT_FILL, INK).replace('r="13"', 'r="15"').replace('font-size="13"', 'font-size="11.5"')


def exc_marker(x, y, label):
    return f'<circle cx="{x}" cy="{y}" r="13" fill="{RED}" stroke="{RED}"/>' + text(x, y + 1, label, 11, "bold", "white", "middle")


def diamond(cx, cy, w, h, rows, sub=None):
    out = f'<polygon points="{cx},{cy - h / 2} {cx + w / 2},{cy} {cx},{cy + h / 2} {cx - w / 2},{cy}" fill="white" stroke="{BLACK}" stroke-width="1.5"/>'
    out += lines(cx, cy - (7 if sub else 0), rows, 13, "bold")
    if sub:
        out += text(cx, cy + 14, sub, 11, "normal", GREY, "middle")
    return out


def row_layout(items):
    fixed = sum(DIAMOND_W + 40 + 16 if it[0] == "branch" else APPROVE_W if it[0] == "approve" else 0 for it in items)
    n_cards = sum(it[0] == "card" for it in items)
    n_branch = sum(it[0] == "branch" for it in items)
    gaps = max(len(items) - 1, 1)
    avail = CONTENT_X1 - CONTENT_X0
    share = (avail - fixed - gaps * MIN_GAP) / max(n_cards + n_branch, 1)
    cw, bcw = min(CARD_MAX, share), min(BRANCH_CARD_MAX, share)
    return cw, bcw, (avail - fixed - n_cards * cw - n_branch * bcw) / gaps


def phase_header(x, y, w, num, name, steps):
    """Highlighted phase heading: a light-blue band across the top of the region, with a dark phase-number tab."""
    band = (f'<path d="M{x},{y + 34} V{y + 12} a12,12 0 0 1 12,-12 H{x + w - 12} a12,12 0 0 1 12,12 V{y + 34} Z" '
            f'fill="{NEW_FILL}" stroke="{NEW_LINE}" stroke-width="1.5"/>')
    tab = f'<path d="M{x},{y + 34} V{y + 12} a12,12 0 0 1 12,-12 H{x + 104} V{y + 34} Z" fill="{NEW_LINE}"/>'
    return (band + tab + text(x + 52, y + 18, f"Phase {num}", 14, "bold", "white", "middle")
            + text(x + 118, y + 18, name, 15, "bold", INK) + text(x + w - 16, y + 18, steps, 12.5, "normal", GREY, "end"))


def main(out, highlight=False):
    b = [title_bar(W, "Benefit Plan Lifecycle",
                   "Renewal window → BPL intake → Benefit types and carriers → Plan mapping → Plan-year setup → Review → Activation → Live")]
    y = 104
    for num, title, steps, _hcol, _tint, _accent, _bin, bout, items in PHASES:
        kinds = {it[0] for it in items}
        h = 206 if "branch" in kinds else 214 if "approve" in kinds else 156
        h += 12 if highlight else 0
        name = " ".join(title).capitalize()
        if highlight:
            b.append(region(X0, y, W - 2 * X0, h, ""))
            b.append(phase_header(X0, y, W - 2 * X0, num, name, steps))
        else:
            b.append(region(X0, y, W - 2 * X0, h, f"Phase {num} – {name}   ({steps})", pos="tl"))
        cy = y + 34 + (h - 34) / 2 + (6 if highlight else 0)
        if "approve" in kinds:
            cy -= 16
        cw, bcw, gap = row_layout(items)
        x, prev, n = CONTENT_X0, None, 0
        major = int(num)
        for it in items:
            kind = it[0]
            if kind == "card":
                _, _ico, t, sub, pill, exc, _w = it
                n += 1
                if prev:
                    b.append(arrow([(prev, cy), (x - 2, cy)], "black"))
                label = f"{major}.{n}" if not (num == "06" and t == "Live offering") else None
                b.append(step_box(x, cy, cw, CARD_H, label, t, sub, pill, exc))
                prev = x + cw
                x += cw + gap
            elif kind == "branch":
                _, q, yes, no = it
                n += 1
                if prev:
                    b.append(arrow([(prev, cy), (x - 2, cy)], "black"))
                dcx = x + DIAMOND_W / 2
                b.append(diamond(dcx, cy, DIAMOND_W, DIAMOND_H, q))
                b.append(step_no(x + DIAMOND_W / 2 - 34, cy - DIAMOND_H / 2 + 6, f"{major}.{n}"))
                bx = x + DIAMOND_W + 40
                yy, ny = cy - 42, cy + 42
                b.append(arrow([(dcx + DIAMOND_W / 2 - 20, cy - 12), (bx - 2, yy)], "black", "Yes", (bx - 26, cy - 40), fs=11.5))
                b.append(arrow([(dcx + DIAMOND_W / 2 - 20, cy + 12), (bx - 2, ny)], "black", "No", (bx - 26, cy + 40), fs=11.5))
                b.append(step_box(bx, yy, bcw, BRANCH_CARD_H, None, yes[1], yes[2]))
                b.append(step_box(bx, ny, bcw, BRANCH_CARD_H, None, no[1], no[2]))
                mx = bx + bcw + 16
                b.append(f'<path d="M{bx + bcw:.1f},{yy} H{mx:.1f} V{ny} H{bx + bcw:.1f}" fill="none" stroke="{BLACK}" stroke-width="1.8"/>')
                prev = mx
                x = mx + gap
            elif kind == "approve":
                n += 1
                b.append(arrow([(prev, cy), (x - 2, cy)], "black"))
                dcx = x + APPROVE_W / 2
                b.append(diamond(dcx, cy, APPROVE_W, 96, ["Approve?"], "not the requester"))
                b.append(step_no(x + APPROVE_W / 2 - 38, cy - 48 + 8, f"{major}.{n}"))
                rw, ry = 300, cy + 82
                rx = min(dcx - rw / 2, W - X0 - 16 - rw)
                b.append(arrow([(dcx, cy + 48), (dcx, ry - 15)], "red", "No", (dcx + 22, cy + 60), dash=True, fs=11.5))
                b.append(f'<rect x="{rx:.1f}" y="{ry - 14}" width="{rw}" height="28" fill="white" stroke="{RED}" stroke-width="1.5"/>')
                b.append(exc_marker(rx + 18, ry, "E3"))
                b.append(text(rx + 38, ry + 1, "Returned with a reason to 02, 03 or 04", 12, "bold", INK))
                prev = x + APPROVE_W
                x += APPROVE_W + gap
        if bout:
            lbl = ("Yes", (prev + 20, cy - 14)) if "approve" in kinds else (None, None)
            b.append(arrow([(prev, cy), (END_X, cy)], "black", lbl[0], lbl[1], fs=11.5))
            b.append(text(END_X + 10, cy + 1, f"Phase {NEXT[num]}", 15, "bold"))
        y += h + 14

    # exception handling panel and legend
    ey, eh = y + 30, 220
    lw = 300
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
    chain = ["Status: Failed", "Nothing changes", "Admin retries", "Back to the same step"]
    cx = X0 + 20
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
    main(sys.argv[1], highlight="--highlight" in sys.argv)
