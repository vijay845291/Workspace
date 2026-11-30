"""Benefit Plan Lifecycle diagram in the approved "Designer" style (archive/export/Designer (1).png).

One row per phase: a coloured block on the left (number, name, steps), then icon cards, decisions with
Yes/No branches, status pills, exception badges and an arrow that continues to the next phase.
A key line under the subtitle explains the Bulk pill and E badges; exceptions bar at the bottom. Content follows PRD v1.2, TDD 2026.11.29 and D-24..D-28.

Usage: python -I tools/draw_lifecycle.py docs/diagrams/benefit-plan-lifecycle.svg
"""
import sys
from html import escape

FONT = "Segoe UI, Helvetica, Arial, sans-serif"
INK, SUB, ARROW, RED = "#1e293b", "#475569", "#1e3a8a", "#dc2626"
W = 1720
HEAD_W = 200
X0 = 20
# Every row fills the same content width; the "Phase 0N" labels sit in one column on the right.
CONTENT_X0 = X0 + HEAD_W + 24
END_X = W - X0 - 112          # where the continue arrow ends
CONTENT_X1 = END_X - 34       # right edge of the last step
CARD_H, BRANCH_CARD_H = 80, 62
MIN_GAP, CARD_MAX, BRANCH_CARD_MAX = 32, 228, 220
DIAMOND_W, APPROVE_W = 132, 140

# Icons (24 x 24, stroke), drawn in the card's accent colour.
ICONS = {
    "calendar": '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M16 3v4M8 3v4M3 10h18M8 14h2M14 14h2M8 18h2"/>',
    "doc-plus": '<path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z"/><path d="M14 3v5h5M12 11v6M9 14h6"/>',
    "clock": '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
    "search-doc": '<path d="M13 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h4"/><path d="M13 3v5h5v3"/><circle cx="16" cy="16" r="3"/><path d="M18.5 18.5 21 21"/>',
    "database": '<ellipse cx="12" cy="6" rx="7" ry="3"/><path d="M5 6v12c0 1.7 3.1 3 7 3s7-1.3 7-3V6M5 12c0 1.7 3.1 3 7 3s7-1.3 7-3"/>',
    "tag": '<path d="M3 12V4a1 1 0 0 1 1-1h8l9 9-9 9z"/><circle cx="8" cy="8" r="1.5"/>',
    "doc": '<path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8z"/><path d="M14 3v5h5M9 13h6M9 17h6"/>',
    "people": '<circle cx="9" cy="8" r="3"/><path d="M3 20c0-3.3 2.7-6 6-6s6 2.7 6 6"/><circle cx="17" cy="9" r="2.5"/><path d="M16 14c2.8 0 5 2.2 5 5"/>',
    "building": '<path d="M3 21h18M5 21V8l7-5 7 5v13M9 21v-5h6v5"/>',
    "checklist": '<rect x="4" y="3" width="16" height="18" rx="2"/><path d="m8 9 1.5 1.5L12 8M8 15l1.5 1.5L12 14M14 9.5h3M14 15.5h3"/>',
    "link": '<path d="M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1"/><path d="M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1"/>',
    "door": '<path d="M14 3H6v18h8"/><path d="M10 12h11M18 9l3 3-3 3"/>',
    "pin": '<path d="M12 21s-7-6.2-7-11a7 7 0 0 1 14 0c0 4.8-7 11-7 11z"/><circle cx="12" cy="10" r="2.5"/>',
    "gear": '<circle cx="12" cy="12" r="3"/><path d="M12 2v3M12 19v3M4.9 4.9l2.1 2.1M17 17l2.1 2.1M2 12h3M19 12h3M4.9 19.1 7 17M17 7l2.1-2.1"/>',
    "layers": '<path d="m12 3 9 5-9 5-9-5z"/><path d="m3 13 9 5 9-5"/>',
    "shield": '<path d="M12 3 20 6v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z"/><path d="m9 12 2 2 4-4"/>',
    "sliders": '<path d="M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12M20 18h0"/><circle cx="16" cy="6" r="2"/><circle cx="10" cy="12" r="2"/><circle cx="18" cy="18" r="2"/>',
    "compare": '<path d="M7 4v16M17 4v16"/><path d="M3 8h8M13 16h8M9 6l2 2-2 2M15 14l-2 2 2 2"/>',
    "eye": '<path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>',
    "rocket": '<path d="M5 15c-1.5 1.3-2 5-2 5s3.7-.5 5-2"/><path d="M9 15 6 12l2-4c3-5 8-6 13-6 0 5-1 10-6 13l-4 2z"/><circle cx="15" cy="9" r="1.5"/>',
    "chart": '<path d="M4 20V10M10 20V4M16 20v-7M22 20H2"/>',
    "check-circle": '<circle cx="12" cy="12" r="9"/><path d="m8 12 3 3 5-6"/>',
    "globe": '<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3c3 3.5 3 14.5 0 18M12 3c-3 3.5-3 14.5 0 18"/>',
    "alert": '<path d="M12 3 2 20h20z"/><path d="M12 10v4M12 17h0"/>',
    "undo": '<path d="M9 14 4 9l5-5"/><path d="M4 9h10a6 6 0 0 1 0 12h-3"/>',
    "user": '<circle cx="12" cy="8" r="4"/><path d="M4 21c0-4.4 3.6-8 8-8s8 3.6 8 8"/>',
    "refresh": '<path d="M20 11a8 8 0 0 0-14.9-3M4 13a8 8 0 0 0 14.9 3"/><path d="M5 3v5h5M19 21v-5h-5"/>',
}

# Phases: (number, title lines, steps label, header colour, row tint, accent, letter badge in, letter badge out, items)
# Items: ("card", icon, title, [sub lines], pill or None, E-badge or None, width)
#        ("branch", question lines, (yes card), (no card))   cards as (icon, title, [sub], width)
#        ("approve",)                                         decision with yes -> continue and no -> E3 below
#        ("end", text)                                         final message
PHASES = [
    ("01", ["START AND", "LOAD"], "Steps 1.1 – 1.5", "#2f5be0", "#eef3ff", "#2f5be0", None, "P", [
        ("card", "calendar", "Open renewal window", ["Exchange · quarter · year", "At most 3 months"], None, None, 190),
        ("card", "doc-plus", "Create setup", ["First day of the", "new plan year"], ("Pending", "#dbeafe"), None, 170),
        ("card", "clock", "Scheduler picks it up", ["Oldest first · run lock"], ("In progress", "#fde68a"), None, 190),
        ("card", "search-doc", "Read-only BPL call", ["Check full response", "Keep a snapshot"], None, "E1", 185),
        ("card", "database", "Load and sort plans", ["New · Continuing ·", "Renamed · Going away"], ("New plans hidden", "#e5e7eb"), None, 195),
    ]),
    ("02", ["BENEFIT TYPES", "AND CARRIERS"], "Steps 2.1 – 2.3", "#7048e8", "#f3f0ff", "#7048e8", "P", "Q", [
        ("branch", ["New benefit", "type?"], ("tag", "Map, keep or create", ["Map to a BSS type or", "create a new one"], 185), ("tag", "Reuse benefit types", ["Nothing new in BPL"], 185)),
        ("branch", ["BPL carrier", "not mapped?"], ("building", "Create offering carrier", ["Unique name", "ZIP optional"], 190), ("building", "Reuse carrier mapping", ["Rename · remove", "an unused carrier"], 190)),
        ("card", "checklist", "Checks pass", ["Benefit type and", "carrier checks"], None, "E2", 160),
    ]),
    ("03", ["PLAN", "MAPPING"], "Steps 3.1 – 3.4", "#1f6fb2", "#eaf4fb", "#1f6fb2", "Q", "R", [
        ("card", "link", "Assign carriers", ["Select all plans of a", "BPL carrier at once"], ("Bulk", "#dbeafe"), None, 190),
        ("card", "door", "Decide going-away plans", ["Confirm, or keep with a reason", "End: last day of current year"], ("Bulk", "#dbeafe"), None, 225),
        ("card", "pin", "Base to regional plans", ["One · a selection ·", "or by file upload"], ("Bulk", "#dbeafe"), None, 190),
        ("card", "checklist", "Checks pass", ["Mapping checks, and", "Phase 02 again"], None, "E2", 165),
    ]),
    ("04", ["PLAN-YEAR", "SETUP"], "Steps 4.1 – 4.6", "#13917f", "#e8f7f3", "#13917f", "R", "S", [
        ("card", "people", "Add new plan year", ["Cohort of the", "quarter first"], None, None, 180),
        ("card", "gear", "Offering rules", ["Rule sets · flags ·", "configs · carrier rules"], None, None, 175),
        ("card", "layers", "Bundles", ["Bundle plans ·", "NAICS defaults"], None, None, 150),
        ("card", "shield", "Life & disability", ["Options and", "default plans"], None, None, 155),
        ("card", "sliders", "Supplements", ["Excess options ·", "voluntary plan types"], None, None, 165),
        ("card", "checklist", "Checks pass", ["Plan-year checks,", "and 02, 03 again"], None, "E2", 155),
    ]),
    ("05", ["REVIEW AND", "APPROVE"], "Steps 5.1 – 5.4", "#d99a0b", "#fdf6e3", "#b7791f", "S", "T", [
        ("card", "checklist", "Full validation", ["Every rule of", "the library"], None, "E2", 160),
        ("card", "compare", "Compare", ["Same quarter last year ·", "latest quarter"], None, None, 190),
        ("card", "eye", "Preview", ["Setup is locked"], ("Awaiting approval", "#fde68a"), None, 175),
        ("approve",),
    ]),
    ("06", ["ACTIVATE AND", "RECONCILE"], "Steps 6.1 – 6.3", "#2f7f99", "#e7f2f6", "#2f7f99", "T", None, [
        ("card", "rocket", "Activate as one step", ["All new plans live together", "Going-away end · names apply"], None, "E4", 235),
        ("card", "chart", "Reconcile", ["Matches what", "was approved"], None, None, 165),
        ("card", "check-circle", "Setup complete", ["Report stored"], ("Completed", "#bbf7d0"), None, 170),
        ("card", "globe", "Live offering", ["Everyone can see it", "(read only)"], None, None, 175),
    ]),
]
NEXT = {"01": "02", "02": "03", "03": "04", "04": "05", "05": "06"}
BADGE_COL = {"P": "#5b4fe0", "Q": "#2563eb", "R": "#6d4ae0", "S": "#15916f", "T": "#d98e04"}


def t(x, y, s, size=12, weight="normal", color=INK, anchor="start", style="normal"):
    return (f'<text x="{x:.1f}" y="{y:.1f}" font-family="{FONT}" font-size="{size}" font-weight="{weight}" '
            f'font-style="{style}" fill="{color}" text-anchor="{anchor}" dominant-baseline="middle">{escape(s)}</text>')


def icon(name, x, y, colour, size=26):
    s = size / 24
    return (f'<g transform="translate({x:.1f},{y:.1f}) scale({s:.3f})" fill="none" stroke="{colour}" stroke-width="1.8" '
            f'stroke-linecap="round" stroke-linejoin="round">{ICONS[name]}</g>')


def arrow(x1, y1, x2, y2, colour=ARROW, dashed=False):
    dash = ' stroke-dasharray="6 4"' if dashed else ""
    mk = "ar" if colour == RED else "a"
    return f'<path d="M{x1:.1f},{y1:.1f} L{x2:.1f},{y2:.1f}" stroke="{colour}" stroke-width="1.7"{dash} fill="none" marker-end="url(#{mk})"/>'


def ebadge(x, y, label):
    return f'<circle cx="{x}" cy="{y}" r="11" fill="{RED}"/>' + t(x, y + 0.5, label, 10.5, "700", "white", "middle")


def letter(x, y, ch):
    return f'<circle cx="{x}" cy="{y}" r="17" fill="{BADGE_COL[ch]}"/>' + t(x, y + 1, ch, 15, "700", "white", "middle")


def card(x, cy, w, h, accent, ico, title, sub, pill=None, e=None):
    y = cy - h / 2
    # centre the icon and text block in the card (estimated text widths)
    block = 36 + max([len(title) * 7.4] + [len(s) * 6.0 for s in sub] + ([12 + len(pill[0]) * 6.6] if pill else []))
    left = x + max(12, (w - block) / 2)
    out = [f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h}" rx="8" fill="white" stroke="{accent}" stroke-width="1.4"/>',
           icon(ico, left, cy - 13 - (8 if pill else 0), accent)]
    tx = left + 36
    lines = [(title, 13, "700", INK)] + [(s, 11.2, "normal", SUB) for s in sub]
    total = len(lines) * 15 + (22 if pill else 0)
    ty = cy - total / 2 + 8
    for s, size, weight, colour in lines:
        out.append(t(tx, ty, s, size, weight, colour))
        ty += 15
    if pill:
        label, fill = pill
        pw = 12 + len(label) * 6.6
        out.append(f'<rect x="{tx - 2:.1f}" y="{ty - 4:.1f}" width="{pw:.1f}" height="19" rx="9.5" fill="{fill}"/>')
        out.append(t(tx - 2 + pw / 2, ty + 5.5, label, 11, "600", INK, "middle"))
    if e:
        out.append(ebadge(x + w - 6, y + 4, e))
    return out


def diamond(cx, cy, w, h, accent, lines, bold=True):
    out = [f'<polygon points="{cx},{cy - h / 2} {cx + w / 2},{cy} {cx},{cy + h / 2} {cx - w / 2},{cy}" fill="white" stroke="{accent}" stroke-width="1.6"/>']
    ty = cy - (len(lines) - 1) * 8
    for s in lines:
        out.append(t(cx, ty, s, 12.5, "700" if bold else "normal", INK, "middle"))
        ty += 16
    return out


def row_layout(items):
    """Card width, branch-card width and gap so that the row runs from CONTENT_X0 to CONTENT_X1."""
    fixed = sum(DIAMOND_W + 36 + 14 if it[0] == "branch" else APPROVE_W if it[0] == "approve" else 0 for it in items)
    n_cards = sum(it[0] == "card" for it in items)
    n_branch = sum(it[0] == "branch" for it in items)
    gaps = max(len(items) - 1, 1)
    avail = CONTENT_X1 - CONTENT_X0
    share = (avail - fixed - gaps * MIN_GAP) / max(n_cards + n_branch, 1)
    cw, bcw = min(CARD_MAX, share), min(BRANCH_CARD_MAX, share)
    gap = (avail - fixed - n_cards * cw - n_branch * bcw) / gaps
    return cw, bcw, gap


def main(out):
    p = []
    y = 136
    rows = []
    for ph in PHASES:
        kinds = {it[0] for it in ph[8]}
        h = 178 if "branch" in kinds else 172 if "approve" in kinds else 140
        rows.append((ph, y, h))
        y += h + 12
    ex_y = y + 4
    height = ex_y + 136 + 24

    p.append(f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{height}" viewBox="0 0 {W} {height}">')
    p.append('<defs>'
             f'<marker id="a" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="{ARROW}"/></marker>'
             f'<marker id="ar" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="{RED}"/></marker>'
             '</defs>')
    p.append(f'<rect width="{W}" height="{height}" fill="white"/>')
    p.append(t(W / 2, 42, "Benefit Plan Lifecycle", 38, "800", "#1e2a5a", "middle"))
    p.append(t(W / 2, 80, "Renewal window  →  BPL intake  →  Benefit types and carriers  →  Plan mapping  →  Plan-year setup  →  Review  →  Activation  →  Live", 17, "500", "#334155", "middle"))
    # key line: the two symbols that need explaining
    kx = W / 2 - 262
    p.append(f'<rect x="{kx}" y="104" width="38" height="18" rx="9" fill="#dbeafe"/>' + t(kx + 19, 113.5, "Bulk", 10.5, "600", INK, "middle"))
    p.append(t(kx + 46, 113.5, "many plans at once", 12, "normal", SUB))
    p.append(t(kx + 182, 113.5, "·", 14, "700", SUB, "middle"))
    p.append(ebadge(kx + 206, 113, "E1"))
    p.append(t(kx + 224, 113.5, "exception path, see Exception handling at the bottom", 12, "normal", SUB))

    for (num, title, steps, hcol, tint, accent, bin_, bout, items), y0, h in rows:
        cy = y0 + h / 2
        p.append(f'<rect x="{X0}" y="{y0}" width="{W - 2 * X0}" height="{h}" rx="10" fill="{tint}"/>')
        p.append(f'<path d="M{X0 + 10},{y0} h{HEAD_W - 10} v{h} h-{HEAD_W - 10} a10,10 0 0 1 -10,-10 v-{h - 20} a10,10 0 0 1 10,-10z" fill="{hcol}"/>')
        ty = y0 + 30
        p.append(t(X0 + 18, ty, num, 30, "800", "white")); ty += 34
        for line in title:
            p.append(t(X0 + 18, ty, line, 16, "700", "white")); ty += 20
        p.append(t(X0 + 18, ty + 2, steps, 13, "normal", "#eef2ff"))

        cw, bcw, gap = row_layout(items)
        x = CONTENT_X0
        prev_right = None
        for it in items:
            kind = it[0]
            if kind == "card":
                _, ico, title_, sub, pill, e, _w = it
                if prev_right:
                    p.append(arrow(prev_right[0] + 2, cy, x - 3, cy))
                p.extend(card(x, cy, cw, CARD_H, accent, ico, title_, sub, pill, e))
                prev_right = (x + cw, cy)
                x += cw + gap
            elif kind == "branch":
                _, q, yes, no = it
                dw, dh = DIAMOND_W, 84
                dcx = x + dw / 2
                if prev_right:
                    p.append(arrow(prev_right[0] + 2, cy, x - 3, cy))
                p.extend(diamond(dcx, cy, dw, dh, accent, q))
                bx = x + dw + 36
                bw = bcw
                yy, ny = cy - 40, cy + 40
                # yes / no lines from the diamond to the two cards
                p.append(f'<path d="M{dcx + dw / 2 - 18},{cy - 12} L{bx - 3},{yy}" stroke="{ARROW}" stroke-width="1.6" fill="none" marker-end="url(#a)"/>')
                p.append(f'<path d="M{dcx + dw / 2 - 18},{cy + 12} L{bx - 3},{ny}" stroke="{ARROW}" stroke-width="1.6" fill="none" marker-end="url(#a)"/>')
                p.append(t(bx - 30, yy - 8, "Yes", 11.5, "700", INK, "middle"))
                p.append(t(bx - 30, ny + 10, "No", 11.5, "700", INK, "middle"))
                p.extend(card(bx, yy, bw, BRANCH_CARD_H, accent, yes[0], yes[1], yes[2]))
                p.extend(card(bx, ny, bw, BRANCH_CARD_H, accent, no[0], no[1], no[2]))
                mx = bx + bw + 14
                p.append(f'<path d="M{bx + bw},{yy} H{mx} V{ny} H{bx + bw}" stroke="{ARROW}" stroke-width="1.6" fill="none"/>')
                prev_right = (mx, cy)
                x = mx + gap
            elif kind == "approve":
                dw, dh = APPROVE_W, 92
                dcx = x + dw / 2
                p.append(arrow(prev_right[0] + 2, cy - 14, x - 3, cy - 14))
                p.extend(diamond(dcx, cy - 14, dw, dh, accent, ["Approve?", ""]))
                p.append(t(dcx, cy, "not the requester", 10.5, "normal", SUB, "middle"))
                # yes -> continue badge
                prev_right = (x + dw, cy - 14)
                p.append(t(x + dw + 22, cy - 28, "Yes", 11.5, "700", INK, "middle"))
                # no -> returned card below the diamond
                ry = cy + 58
                p.append(f'<path d="M{dcx},{cy - 14 + dh / 2} L{dcx},{ry - 14}" stroke="{RED}" stroke-width="1.7" fill="none" marker-end="url(#ar)"/>')
                p.append(t(dcx + 10, cy + 40, "No", 11.5, "700", RED))
                rw = 270
                rx0 = min(dcx - rw / 2, W - X0 - 12 - rw)
                p.append(f'<rect x="{rx0}" y="{ry - 13}" width="{rw}" height="26" rx="6" fill="#fee2e2" stroke="{RED}"/>')
                p.append(ebadge(rx0 + 16, ry, "E3"))
                p.append(t(rx0 + 34, ry + 0.5, "Returned with a reason to 02, 03 or 04", 11.5, "700", "#991b1b"))
                x += dw + gap
        # continue to the next phase: every row ends in the same column
        if bout:
            cyy = cy - 14 if any(i[0] == "approve" for i in items) else cy
            p.append(arrow(prev_right[0] + 2, cyy, END_X, cyy))
            p.append(t(END_X + 10, cyy + 1, f"Phase {NEXT[num]}", 15, "700", INK))

    # exceptions bar
    ey = ex_y
    eh = 136
    p.append(f'<rect x="{X0}" y="{ey}" width="{W - 2 * X0}" height="{eh}" rx="10" fill="#fdecec" stroke="#f3a9a9"/>')
    p.append(t(X0 + 20, ey + 24, "Exception handling — controlled retry", 17, "700", INK))
    ex = [("E1", "BPL can't be read or is invalid"), ("E2", "A check fails: fix and re-check"), ("E3", "Approval returned"), ("E4", "Activation fails: rolls back")]
    ex_x = X0 + 24
    for code, label in ex:
        p.append(ebadge(ex_x + 11, ey + 54, code))
        p.append(t(ex_x + 28, ey + 54.5, label, 12, "normal", INK))
        ex_x += 40 + len(label) * 6.4
    # retry chain
    cx0 = X0 + 40
    chain = [("alert", "Status: Failed", RED, "#fee2e2"), ("undo", "Nothing changes", INK, "white"), ("user", "Admin retry", INK, "white"), ("refresh", "Back to the same step", INK, "white")]
    cxx = cx0 - 15
    for i, (ico, label, colour, fill) in enumerate(chain):
        w = 38 + len(label) * 7
        p.append(f'<rect x="{cxx}" y="{ey + 70}" width="{w}" height="34" rx="6" fill="{fill}" stroke="#f3a9a9"/>')
        p.append(icon(ico, cxx + 8, ey + 76, colour if colour == RED else "#334155", 22))
        p.append(t(cxx + 36, ey + 87.5, label, 12, "600", colour))
        if i < len(chain) - 1:
            p.append(arrow(cxx + w + 2, ey + 87, cxx + w + 18, ey + 87, RED))
        cxx += w + 20
    p.append(t(X0 + 24, ey + 120, "Also: an Admin can re-pull when BPL changes after loading (work on unchanged plans is kept), or cancel before activation (new plans removed, they were never visible).", 11, "normal", SUB))
    p.append("</svg>")
    with open(out, "w", encoding="utf-8") as f:
        f.write("".join(p))
    print("written", out, f"{W}x{height}")


if __name__ == "__main__":
    main(sys.argv[1])
