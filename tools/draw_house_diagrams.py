"""Draw the BSS Data Setup diagrams in the TriNet house style used by the
Prospect, Bundles, Plan Mapping and Census-to-Quote E2E and TDD documents
(input/reference/team-docs): plain draw.io look, white boxes with dark borders,
dashed platform regions, red request / green response / blue publish /
purple subscribe arrows with "Step n:" labels, a key box, and sequence
diagrams with yellow participant headers, dashed lifelines, activation bars
and "[n]" numbered messages.

Usage: python -I tools/draw_house_diagrams.py docs/diagrams
Writes SVG files; render PNG with a headless browser (see docs/diagrams/README).
"""
import os
import sys
from html import escape

FONT = "Helvetica, Arial, sans-serif"
INK = "#1f1f1f"
GREY = "#666666"
RED = "#e06666"
GREEN = "#6aa84f"
BLUE = "#1c5fd6"
PURPLE = "#8e7cc3"
BLACK = "#222222"
NEW_FILL, NEW_LINE = "#dae8fc", "#6c8ebf"
INT_FILL, INT_LINE = "#fff2cc", "#d6b656"
COLOURS = {"red": RED, "green": GREEN, "blue": BLUE, "purple": PURPLE, "black": BLACK, "grey": GREY}


def tw(s, fs):
    return len(s) * fs * 0.53


def text(x, y, s, fs=13, weight="normal", fill=INK, anchor="start", italic=False, underline=False):
    st = ' font-style="italic"' if italic else ""
    ud = ' text-decoration="underline"' if underline else ""
    return (f'<text x="{x:.1f}" y="{y:.1f}" font-family="{FONT}" font-size="{fs}" font-weight="{weight}" '
            f'fill="{fill}" text-anchor="{anchor}" dominant-baseline="middle"{st}{ud}>{escape(s)}</text>')


def lines(x, y, rows, fs=13, weight="normal", fill=INK, anchor="middle", gap=None):
    gap = gap or fs * 1.3
    y0 = y - gap * (len(rows) - 1) / 2
    return "".join(text(x, y0 + i * gap, r, fs, weight if i == 0 else "normal", fill, anchor) for i, r in enumerate(rows))


def box(x, y, w, h, rows, fill="white", stroke=BLACK, fs=13, dash=False, rx=0, sw=1.5, first_bold=True):
    d = ' stroke-dasharray="6 4"' if dash else ""
    out = f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{fill}" stroke="{stroke}" stroke-width="{sw}"{d}/>'
    out += lines(x + w / 2, y + h / 2, rows, fs, "bold" if first_bold else "normal")
    return out


def region(x, y, w, h, label, fill="#f5f5f5", stroke="#9e9e9e", pos="tr", fs=15):
    out = f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="12" fill="{fill}" stroke="{stroke}" stroke-width="1.5" stroke-dasharray="4 4"/>'
    if pos == "tr":
        out += text(x + w - 14, y + 20, label, fs, "bold", INK, "end")
    else:
        out += text(x + 14, y + 20, label, fs, "bold", INK)
    return out


def cylinder(x, y, w, h, rows, fill=NEW_FILL, stroke=NEW_LINE, fs=12.5):
    ry = 9
    out = (f'<path d="M{x},{y + ry} v{h - 2 * ry} a{w / 2},{ry} 0 0 0 {w},0 v-{h - 2 * ry}" fill="{fill}" stroke="{stroke}" stroke-width="1.5"/>'
           f'<ellipse cx="{x + w / 2}" cy="{y + ry}" rx="{w / 2}" ry="{ry}" fill="{fill}" stroke="{stroke}" stroke-width="1.5"/>')
    out += lines(x + w / 2, y + h / 2 + 6, rows, fs, "bold")
    return out


def person(cx, cy, label, fs=13):
    return (f'<circle cx="{cx}" cy="{cy - 14}" r="10" fill="none" stroke="#333" stroke-width="2.2"/>'
            f'<path d="M{cx - 18},{cy + 16} v-6 a12,12 0 0 1 12,-12 h12 a12,12 0 0 1 12,12 v6" fill="none" stroke="#333" stroke-width="2.2"/>'
            + text(cx, cy + 32, label, fs, "normal", INK, "middle"))


def defs():
    m = "".join(
        f'<marker id="m-{k}" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="8" markerHeight="8" orient="auto-start-reverse">'
        f'<path d="M0,0 L10,5 L0,10 z" fill="{v}"/></marker>' for k, v in COLOURS.items())
    m += (f'<marker id="m-open" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="9" markerHeight="9" orient="auto-start-reverse">'
          f'<path d="M0,0 L10,5 L0,10" fill="none" stroke="{GREY}" stroke-width="1.4"/></marker>')
    return f"<defs>{m}</defs>"


def arrow(points, colour="red", label=None, lpos=None, dash=False, both=False, lanchor="middle", fs=12):
    c = COLOURS[colour]
    d = "M" + " L".join(f"{x},{y}" for x, y in points)
    da = ' stroke-dasharray="6 4"' if dash else ""
    st = f' marker-start="url(#m-{colour})"' if both else ""
    out = (f'<path d="{d}" fill="none" stroke="white" stroke-width="6"/>'
           f'<path d="{d}" fill="none" stroke="{c}" stroke-width="1.8"{da} marker-end="url(#m-{colour})"{st}/>')
    if label:
        lx, ly = lpos
        rows = label if isinstance(label, list) else [label]
        w = max(tw(r, fs) for r in rows) + 8
        h = len(rows) * fs * 1.3 + 4
        bx = lx - w / 2 if lanchor == "middle" else (lx - 4 if lanchor == "start" else lx - w + 4)
        out += f'<rect x="{bx:.1f}" y="{ly - h / 2:.1f}" width="{w:.1f}" height="{h:.1f}" fill="white"/>'
        out += lines(lx, ly, rows, fs, "normal", INK, lanchor)
    return out


def circle_no(cx, cy, n, fill="#4a86e8", ink="white"):
    return f'<circle cx="{cx}" cy="{cy}" r="13" fill="{fill}" stroke="{"#d6b656" if fill == INT_FILL else fill}" stroke-width="1.5"/>' + text(cx, cy + 1, str(n), 13, "bold", ink, "middle")


def legend(x, y, items, title="", w=250):
    """Key box: one row per symbol. No heading unless a title is given."""
    h = 40 + 30 * len(items)
    out = text(x + w / 2, y - 14, title, 14, "bold", INK, "middle") if title else ""
    out += f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="white" stroke="{BLACK}" stroke-width="1.2"/>'
    for i, (kind, val, lab) in enumerate(items):
        yy = y + 26 + i * 30
        if kind == "line":
            dash = val.endswith("-dash")
            col = val.replace("-dash", "")
            out += (f'<path d="M{x + 18},{yy} H{x + 80}" stroke="{COLOURS[col]}" stroke-width="2"'
                    f'{" stroke-dasharray=\"6 4\"" if dash else ""} marker-end="url(#m-{col})"/>')
        elif kind == "fill":
            f, s = val
            out += f'<rect x="{x + 18}" y="{yy - 10}" width="60" height="20" fill="{f}" stroke="{s}"/>'
        elif kind == "dashbox":
            out += f'<rect x="{x + 18}" y="{yy - 10}" width="60" height="20" fill="white" stroke="{BLACK}" stroke-dasharray="5 3"/>'
        elif kind == "num":
            out += circle_no(x + 48, yy, val[0], val[1], val[2])
        out += text(x + 96, yy + 1, lab, 13)
    return out


def svg(w, h, body):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">' + defs()
            + f'<rect width="{w}" height="{h}" fill="white"/>' + "".join(body) + "</svg>")


def title_bar(w, s, sub=None):
    out = f'<rect x="20" y="16" width="{w - 40}" height="44" rx="4" fill="#efefef" stroke="#bdbdbd"/>' + text(w / 2, 38, s, 20, "bold", INK, "middle")
    if sub:
        out += text(w / 2, 78, sub, 13, "normal", GREY, "middle")
    return out


def steps_panel(x, y, w, title, steps, fs=13, wrap=None):
    import textwrap
    wrap = wrap or int((w - 90) / (fs * 0.5))
    rows = []
    for n, s in steps:
        parts = textwrap.wrap(s, wrap)
        rows.append((n, parts))
    h = 50 + sum(len(p) * fs * 1.45 + 14 for _, p in rows) + 6
    out = f'<rect x="{x}" y="{y}" width="{w}" height="{h:.0f}" fill="white" stroke="{BLACK}" stroke-width="1.2"/>'
    out += text(x + 16, y + 22, title, 14, "bold")
    yy = y + 50
    for n, parts in rows:
        fill, ink = (n[1], n[2]) if isinstance(n, tuple) else ("#4a86e8", "white")
        out += circle_no(x + 30, yy + 2, n[0] if isinstance(n, tuple) else n, fill, ink)
        for i, p in enumerate(parts):
            out += text(x + 54, yy + 2 + i * fs * 1.45, p, fs)
        yy += len(parts) * fs * 1.45 + 6 + 8
    return out, h


# --------------------------------------------------------------------------- E2E: conceptual solution
def conceptual():
    W, H = 1400, 980
    b = []
    b.append(text(W / 2, 40, "BSS Data Setup", 30, "normal", INK, "middle"))
    b.append(text(W / 2, 72, "Conceptual solution: yearly benefit-plan setup for each exchange and OE quarter", 14, "normal", GREY, "middle"))
    for cx, lab in [(330, "Admin"), (580, "CDM and Business team"), (830, "Reviewer"), (1080, "Everyone (read only)")]:
        b.append(person(cx, 120, lab))
    # BPL on the left, consumers on the right
    b.append(box(30, 380, 190, 110, ["Benefit Plan Library", "(BPL)", "source of plans,", "read only"], NEW_FILL, NEW_LINE, 13, rx=10))
    b.append(box(1180, 370, 195, 150, ["Consumers", "BSS Transactional", "(main consumer)", "Plan Mapping", "Bundle Management"], NEW_FILL, NEW_LINE, 13, rx=10))
    # big container
    X, Y, CW, CH = 250, 190, 900, 500
    b.append(f'<rect x="{X}" y="{Y}" width="{CW}" height="{CH}" rx="22" fill="#e8f0fb" stroke="{NEW_LINE}" stroke-width="2"/>')
    b.append(text(X + CW / 2, Y + 34, "BSS Data Setup", 22, "bold", INK, "middle"))
    caps = [
        ["Renewal windows", "and setup requests"], ["Load from BPL", "and sort plans"], ["Benefit types", "and carriers"], ["Plan mapping", "carriers, going-away,", "base plans"],
        ["Plan-year setup", "rules, bundles,", "defaults, supplements"], ["Review and", "approve", "(four eyes)"], ["Activate", "all plans at once"], ["Live offering", "read-only view", "by year"],
    ]
    bw, bh, gx = 195, 76, 18
    for i, c in enumerate(caps):
        r, k = divmod(i, 4)
        x = X + 28 + k * (bw + gx)
        y = Y + 62 + r * (bh + 20)
        b.append(box(x, y, bw, bh, c, "#c9dbf5", NEW_LINE, 13, rx=8))
    # automated services
    ay = Y + 270
    b.append(f'<rect x="{X + 28}" y="{ay}" width="{CW - 56}" height="196" rx="12" fill="#f4f8fd" stroke="{NEW_LINE}" stroke-dasharray="6 4" stroke-width="1.5"/>')
    b.append(text(X + CW / 2, ay + 20, "Automated Services", 15, "bold", INK, "middle"))
    svc = [["Scheduler", "one load at a time"], ["Validation", "rule library"], ["Comparison", "last year, last quarter"],
           ["Reconciliation", "live = approved"], ["Audit", "every change"], ["Uploads", "CSV, row results"]]
    sw_, sh = 124, 64
    for i, s in enumerate(svc):
        x = X + 48 + i * (sw_ + 12)
        b.append(box(x, ay + 44, sw_, sh, s, "#c9dbf5", NEW_LINE, 12.5, rx=8))
    b.append(lines(X + CW / 2, ay + 150, ["New plans stay hidden until the approved setup is activated; nothing is copied or staged.",
                                          "Configuration changes take effect on the first day of the new plan year; old values end the day before."],
                   13, "normal", GREY))
    # arrows BPL -> container, container -> consumers
    b.append(arrow([(220, 435), (248, 435)], "black", ["plans, carriers,", "benefit types"], (125, 352), lanchor="middle"))
    b.append(arrow([(1150, 445), (1178, 445)], "black"))
    b.append(lines(1278, 548, ["activated event;", "active plans read", "through the Setup API"], 12, "normal", GREY))
    # data stores
    stores = [["Offering", "benefit plans"], ["Offering", "carriers"], ["Benefit types", "and mapping"], ["Bundles and", "default plans"],
              ["Offering rules", "and configs"], ["Setup requests", "and history"], ["Audit log"], ["BPL snapshots", "and uploads"]]
    cw_, ch_ = 140, 92
    for i, s in enumerate(stores):
        r, k = divmod(i, 4)
        x = 220 + k * 250 - (0 if r == 0 else 0) + (125 if r == 1 else 0) - 60
        y = 730 + r * 118
        b.append(cylinder(x + 60, y, cw_, ch_, s))
    return svg(W, H, b)


# --------------------------------------------------------------------------- E2E: logical solution, current state
def logical_current():
    W = 1400
    b = [title_bar(W, "BSS Data Setup – Current State", "Repeated by an engineer for each of the five exchanges and each OE quarter")]
    # inputs
    b.append(region(30, 100, 300, 360, "Inputs (files)", "#fafafa", pos="tl"))
    b.append(box(55, 140, 250, 80, ["Insurance Services", "DRT and ACA workbooks", "(Excel)"]))
    b.append(box(55, 250, 250, 80, ["PeopleSoft extracts", "Plan-year plans", "Regional plans"]))
    b.append(box(55, 360, 250, 74, ["Prior-year files", "same exchange and quarter"]))
    # engineer
    b.append(region(400, 100, 440, 360, "Engineer workstation", "#fafafa", pos="tl"))
    b.append(box(430, 140, 180, 80, ["Configuration", "edited by hand"]))
    b.append(box(640, 140, 175, 80, ["Workbook headers", "renamed by hand"]))
    b.append(box(480, 260, 290, 74, ["Setup generator", "(standalone tool)"], "#efefef"))
    b.append(box(480, 370, 290, 64, ["SQL and Liquibase", "changelogs"]))
    # review
    b.append(box(430, 500, 250, 76, ["Domain expert", "reviews differences", "by email"]))
    # PEO
    b.append(region(900, 250, 470, 330, "PEO", "#fdf8e7"))
    b.append(box(930, 290, 200, 70, ["Test environment", "deploy"]))
    b.append(cylinder(1170, 280, 170, 92, ["BSS legacy", "database"], "white", BLACK))
    b.append(box(930, 400, 200, 80, ["Validation SQL", "checklist,", "edited per run"]))
    b.append(box(1160, 400, 190, 80, ["api-bss", "Setup APIs"]))
    b.append(cylinder(1160, 600, 190, 92, ["PeopleSoft", "tables"], "white", BLACK))
    # arrows
    b.append(arrow([(305, 180), (380, 180), (380, 297), (478, 297)], "black"))
    b.append(arrow([(305, 290), (380, 290)], "black"))
    b.append(circle_no(380, 238, 1))
    b.append(arrow([(520, 220), (520, 258)], "black"))
    b.append(arrow([(727, 220), (727, 258)], "black"))
    b.append(circle_no(625, 240, 2))
    b.append(arrow([(625, 334), (625, 368)], "black"))
    b.append(circle_no(660, 351, 3))
    b.append(arrow([(305, 397), (362, 397), (362, 540), (428, 540)], "black", dash=True))
    b.append(arrow([(625, 434), (625, 498)], "black", dash=True))
    b.append(circle_no(660, 470, 4))
    b.append(arrow([(770, 412), (885, 412), (885, 325), (928, 325)], "black"))
    b.append(circle_no(885, 365, 5))
    b.append(arrow([(1130, 325), (1168, 325)], "black"))
    b.append(arrow([(1030, 400), (1030, 362)], "black"))
    b.append(arrow([(1130, 440), (1150, 440), (1150, 372), (1210, 372)], "black", dash=True))
    b.append(circle_no(1150, 410, 6))
    b.append(arrow([(1255, 480), (1255, 598)], "red", ["direct reads", "(not allowed on DCP)"], (1255, 548)))
    b.append(circle_no(1225, 503, 7))
    p, h = steps_panel(30, 720, 1340, "Steps", [
        (1, "Insurance Services sends the DRT and ACA workbooks; PeopleSoft provides plan-year and regional plan extracts. Versions used are not recorded."),
        (2, "An engineer edits the configuration (prior plan year, funding amount, starting IDs, folder) and renames duplicate workbook headers by hand."),
        (3, "A standalone generator reads the workbooks and configuration and produces SQL and Liquibase changelogs."),
        (4, "Generated files are compared by hand with last year's files; differences are emailed to a domain expert. Decisions stay in email."),
        (5, "Files are deployed to a test environment and the legacy BSS database."),
        (6, "A long validation SQL script, edited for every run, checks the result; a missed edit can check the wrong quarter or year."),
        (7, "api-bss Setup APIs read PeopleSoft tables directly, which DCP does not allow."),
    ])
    b.append(p)
    return svg(W, int(720 + h + 30), b)


# --------------------------------------------------------------------------- E2E: logical solution, future state
def logical_future():
    W = 1400
    b = [title_bar(W, "BSS Data Setup – Future State", "Business-run, approved setup on DCP; BPL is the single source of plans")]
    b.append(legend(1130, 112, [("fill", (NEW_FILL, NEW_LINE), "New components"), ("num", (1, INT_FILL, INK), "New integrations"),
                                ("num", (1, "#4a86e8", "white"), "Existing integrations"), ("dashbox", None, "Retired after pilot")], "", 240))
    b.append(box(30, 140, 190, 150, ["Setup users", "Admin", "CDM", "Business", "Reviewer"], rx=6))
    # DCP
    b.append(region(250, 100, 860, 560, "DCP  (AWS)"))
    b.append(box(280, 170, 210, 80, ["BSS Data Setup UI", "(ui-hw-bss-datasetup)", "six phase screens"], NEW_FILL, NEW_LINE))
    ax, ay, aw, ah = 560, 140, 300, 250
    b.append(f'<rect x="{ax}" y="{ay}" width="{aw}" height="{ah}" fill="{NEW_FILL}" stroke="{NEW_LINE}" stroke-width="1.5"/>')
    b.append(lines(ax + aw / 2, ay + 30, ["BSS Data Setup API", "(api-bs-hw-bss-datasetup)"], 13, "bold"))
    for i, s in enumerate(["Scheduler (one run at a time)", "Workflow and phases", "Validation and comparison", "Activation and reconciliation", "Audit and uploads"]):
        b.append(box(ax + 20, ay + 62 + i * 36, aw - 40, 30, [s], "white", NEW_LINE, 12.5, first_bold=False))
    b.append(box(930, 160, 160, 80, ["BPL Plan API", "(api-bs-hw-", "benplanlib-plan)"]))
    b.append(cylinder(590, 480, 240, 110, ["Aurora MySQL", "BSS setup schema", "+ active-plan view"]))
    b.append(cylinder(300, 480, 170, 100, ["S3", "BPL snapshots", "and uploads"], "white", BLACK))
    b.append(box(910, 330, 180, 80, ["DCP Event Bus", "(MSK)", "hw-bss-setup-*"], INT_FILL, INT_LINE))
    b.append(box(1130, 360, 240, 140, ["Consumers (read only)", "BSS Transactional API", "(main consumer)", "Plan Mapping API", "Bundle Management API"]))
    # PEO
    b.append(region(250, 690, 860, 150, "PEO"))
    b.append(box(290, 740, 300, 74, ["Legacy BSS (api-bss) Setup APIs", "and setup generator"], dash=True))
    b.append(box(720, 740, 300, 74, ["PeopleSoft read facade", "(temporary)"]))
    # arrows
    b.append(arrow([(220, 210), (278, 210)], "black"))
    b.append(arrow([(490, 210), (558, 210)], "black", both=True))
    b.append(circle_no(524, 186, 1, INT_FILL, INK))
    b.append(arrow([(860, 200), (928, 200)], "black"))
    b.append(circle_no(895, 176, 2, INT_FILL, INK))
    b.append(arrow([(600, 390), (600, 420), (385, 420), (385, 478)], "black"))
    b.append(circle_no(470, 420, 3, INT_FILL, INK))
    b.append(arrow([(710, 390), (710, 478)], "black", both=True))
    b.append(circle_no(735, 434, 4, INT_FILL, INK))
    b.append(arrow([(860, 370), (908, 370)], "black"))
    b.append(circle_no(884, 346, 5, INT_FILL, INK))
    b.append(arrow([(1090, 380), (1128, 380)], "black"))
    b.append(circle_no(1110, 420, 6, INT_FILL, INK))
    b.append(arrow([(1250, 360), (1250, 300), (862, 300)], "black"))
    b.append(circle_no(1000, 300, 7, INT_FILL, INK))
    b.append(arrow([(800, 390), (800, 430), (1060, 430), (1060, 620), (870, 620), (870, 738)], "black"))
    b.append(circle_no(870, 680, 8))
    b.append(arrow([(440, 738), (440, 650), (580, 650), (580, 392)], "grey", dash=True))
    b.append(text(452, 672, "Setup APIs move to DCP, then retire", 12, "normal", GREY))
    p, h = steps_panel(30, 870, 1340, "Steps", [
        ((1, INT_FILL, INK), "Setup users work in the BSS Data Setup UI, which calls the Setup API (REST). Every change is audited with old and new values."),
        ((2, INT_FILL, INK), "The scheduler reads plans, carriers, benefit types, regions and base plans from the BPL Plan API (read only) and checks the whole response."),
        ((3, INT_FILL, INK), "The BPL response is stored in S3 with its SHA-256; uploads and their row results are stored there too."),
        ((4, INT_FILL, INK), "Plans, mappings and plan-year configuration are written to the BSS setup schema. New plans carry the setup request and stay hidden until activation."),
        ((5, INT_FILL, INK), "After approval and activation the API publishes setup activated, completed or failed events."),
        ((6, INT_FILL, INK), "Plan Mapping and Bundle Management receive the activated event."),
        ((7, INT_FILL, INK), "The BSS transactional service, the main consumer, calls the Setup API (GET /plans) for active plans by state, region and bundle. The API reads only the active-plan view, so a setup's plans appear together at activation."),
        (8, "Comparison reads plan-to-employee data through a temporary PeopleSoft read facade instead of direct table reads."),
    ])
    b.append(p)
    return svg(W, int(870 + h + 30), b)


# --------------------------------------------------------------------------- TDD: component diagram
def component():
    W, H = 1580, 990
    b = []
    b.append(legend(30, 770, [("line", "red", "HTTP request / write"), ("line", "green", "HTTP response / read"),
                               ("line", "blue", "Publish"), ("line", "purple", "Subscribe"), ("line", "black", "User I/O")], "", 250))
    # users
    b.append(f'<rect x="30" y="330" width="170" height="270" rx="12" fill="white" stroke="{BLACK}" stroke-width="1.5"/>')
    for i, s in enumerate(["Admin", "CDM", "Business", "Reviewer"]):
        b.append(box(55, 350 + i * 60, 120, 44, [s], first_bold=False))
    b.append(text(115, 620, "Setup users", 14, "bold", INK, "middle"))
    # DCP
    b.append(region(250, 110, 1300, 610, "DCP"))
    b.append(box(290, 172, 210, 74, ["BPL Plan API", "(api-bs-hw-benplanlib-plan)"]))
    b.append(box(290, 400, 210, 74, ["BSS Data Setup UI", "(ui-hw-bss-datasetup)"]))
    b.append(f'<rect x="590" y="330" width="36" height="170" fill="#93c47d" stroke="{BLACK}" stroke-width="1.5"/>')
    b.append(f'<text x="608" y="415" font-family="{FONT}" font-size="13" fill="white" text-anchor="middle" dominant-baseline="middle" transform="rotate(-90 608 415)">Auth Sidecar</text>')
    b.append(f'<rect x="626" y="330" width="300" height="170" fill="white" stroke="{BLACK}" stroke-width="1.5"/>')
    b.append(lines(776, 358, ["BSS Data Setup API", "(api-bs-hw-bss-datasetup)"], 13, "bold"))
    for i, s in enumerate(["Scheduler (ShedLock)", "Validation engine"]):
        b.append(f'<rect x="{650 + i * 140}" y="400" width="128" height="34" fill="#595959" stroke="{BLACK}"/>' + text(714 + i * 140, 418, s, 11.5, "normal", "white", "middle"))
    b.append(f'<rect x="650" y="446" width="268" height="34" fill="#595959" stroke="{BLACK}"/>' + text(784, 464, "Workflow · mapping · activation · audit", 11.5, "normal", "white", "middle"))
    b.append(f'<rect x="560" y="140" width="420" height="120" fill="#f2f2f2" stroke="{BLACK}" stroke-width="1.5"/>')
    b.append(text(770, 162, "DCP Event Bus (MSK)", 16, "normal", INK, "middle"))
    b.append(f'<rect x="590" y="185" width="360" height="56" fill="#fff2cc" stroke="{BLACK}"/>')
    b.append(lines(770, 213, ["hw-bss-setup-activated · -completed · -failed"], 12.5, "normal"))
    b.append(box(1140, 150, 360, 190, ["", "", "", "", ""], first_bold=False))
    b.append(text(1320, 172, "Consumers", 14, "bold", INK, "middle"))
    for i, s in enumerate(["BSS Transactional API (main consumer)", "Plan Mapping API (api-bs-hw-benplanlib-mapping)", "Bundle Mgmt API (api-bs-hw-bss-benbundle)"]):
        b.append(box(1160, 192 + i * 46, 320, 36, [s], fs=12, first_bold=False))
    b.append(cylinder(690, 590, 170, 100, ["Aurora MySQL", "BSS setup schema"]))
    b.append(text(775, 708, "incl. v_offering_benefit_plan_active", 11.5, "normal", GREY, "middle"))
    b.append(cylinder(400, 590, 150, 96, ["S3 bucket", "BPL snapshots,", "uploads"], "white", BLACK))
    # PEO
    b.append(region(900, 760, 650, 200, "PEO", "#fdf8e7"))
    b.append(box(930, 830, 250, 74, ["PeopleSoft read facade", "(temporary, CMP-07)"]))
    b.append(box(1230, 830, 290, 74, ["Legacy BSS API (api-bss)", "Setup APIs: strangled"], dash=True))
    # arrows
    b.append(arrow([(200, 437), (288, 437)], "black", ["Step 1: Setup", "screens (HTTPS)"], (244, 488)))
    b.append(arrow([(500, 425), (588, 425)], "red", ["Step 2: REST", "request"], (544, 388)))
    b.append(arrow([(588, 455), (502, 455)], "green"))
    b.append(arrow([(650, 330), (650, 300), (440, 300), (440, 248)], "red", "Step 3: Read plans, carriers, benefit types (REST)", (548, 300), fs=11.5))
    b.append(arrow([(360, 248), (360, 314), (670, 314), (670, 328)], "green"))
    b.append(arrow([(660, 500), (660, 540), (475, 540), (475, 588)], "red", ["Step 4: Store snapshot", "and uploads (S3)"], (545, 540), fs=11.5))
    b.append(arrow([(745, 500), (745, 588)], "red", ["Step 5: Read/", "write (JDBC)"], (812, 548), lanchor="start", fs=11.5))
    b.append(arrow([(800, 588), (800, 502)], "green"))
    b.append(arrow([(880, 330), (880, 262)], "blue", ["Step 6: Publish", "setup events"], (920, 296), fs=11.5))
    b.append(arrow([(980, 200), (1138, 200)], "purple", ["Step 7: Subscribe", "setup-activated"], (1060, 228), fs=11.5))
    b.append(arrow([(1320, 340), (1320, 370), (928, 370)], "red"))
    b.append(arrow([(928, 395), (1280, 395), (1280, 342)], "green"))
    b.append(lines(1165, 425, ["Step 8: Read active plans by state,", "region and bundle (REST GET /plans)"], 11.5))
    b.append(arrow([(926, 420), (1010, 420), (1010, 828)], "red", ["Step 9: Read", "plan-to-employee", "data (REST)"], (1002, 560), lanchor="end", fs=11.5))
    b.append(arrow([(1040, 828), (1040, 470), (928, 470)], "green"))
    return svg(W, H, b)


# --------------------------------------------------------------------------- TDD: sequence diagrams
def sequence(title, parts, steps, group=None, width=None):
    """parts: list of (key, label lines, kind) kind: actor|box|ext.
    steps: ('m', a, b, label) call, ('r', a, b, label) return, ('s', a, label) self call,
    ('note', label), ('alt', label) ('else', label) ('end',), ('on', key) ('off', key)."""
    gap = 190
    x0 = 110
    xs = {k: x0 + i * gap for i, (k, _, _) in enumerate(parts)}
    W = width or int(x0 + gap * (len(parts) - 1) + 130)
    top = 110
    y = top + 50
    body, frames, acts, open_act = [], [], [], {}
    stack = []
    n = 0
    for st in steps:
        kind = st[0]
        if kind in ("m", "r"):
            _, a, c, lab = st
            n += 1 if kind == "m" else 0
            if kind == "r":
                n += 1
            y += 40
            xa, xc = xs[a], xs[c]
            off = 6
            x1 = xa + (off if xc > xa else -off)
            x2 = xc - (off if xc > xa else -off)
            if kind == "m":
                body.append(f'<path d="M{x1},{y} L{x2},{y}" stroke="{GREY}" stroke-width="1.6" fill="none" marker-end="url(#m-grey)"/>')
            else:
                body.append(f'<path d="M{x1},{y} L{x2},{y}" stroke="{GREY}" stroke-width="1.4" stroke-dasharray="6 4" fill="none" marker-end="url(#m-open)"/>')
            lt = f"[{n}] {lab}"
            lw = tw(lt, 12.5) + 8
            body.append(f'<rect x="{(xa + xc) / 2 - lw / 2:.1f}" y="{y - 20}" width="{lw:.1f}" height="17" fill="white" fill-opacity="0.9"/>')
            body.append(text((xa + xc) / 2, y - 11, lt, 12.5, "normal", INK, "middle"))
        elif kind == "s":
            _, a, lab = st
            n += 1
            y += 40
            xa = xs[a] + 6
            body.append(f'<path d="M{xa},{y - 8} C{xa + 40},{y - 10} {xa + 40},{y + 20} {xa + 2},{y + 18}" stroke="{GREY}" stroke-width="1.6" fill="none" marker-end="url(#m-grey)"/>')
            lt = f"[{n}] {lab}"
            body.append(f'<rect x="{xa + 42}" y="{y - 4}" width="{tw(lt, 12.5) + 8:.1f}" height="17" fill="white" fill-opacity="0.9"/>')
            body.append(text(xa + 46, y + 5, lt, 12.5, "normal", INK, "start"))
            y += 12
        elif kind == "note":
            y += 42
            w = tw(st[1], 12.5) + 30
            cx = (xs[st[2]] + xs[st[3]]) / 2 if len(st) > 3 else W / 2
            body.append(f'<rect x="{cx - w / 2}" y="{y - 14}" width="{w}" height="28" fill="#fff2cc" stroke="{INT_LINE}"/>' + text(cx, y, st[1], 12.5, "normal", INK, "middle"))
        elif kind == "alt":
            y += 34
            stack.append({"y": y, "d": len(stack), "labels": [(y, st[1], st[2] if len(st) > 2 else "alt")]})
            y += 10
        elif kind == "else":
            y += 30
            stack[-1]["labels"].append((y, st[1], None))
            y += 6
        elif kind == "end":
            y += 24
            fr = stack.pop()
            frames.append((fr, y))
        elif kind == "on":
            open_act[st[1]] = y - 4
        elif kind == "off":
            acts.append((st[1], open_act.pop(st[1]), y + 12))
    y += 50
    H = int(y + 70)
    b = []
    b.append(text(30, 40, title, 22, "normal", INK))
    b.append(f'<path d="M30,62 H{min(W - 30, 30 + tw(title, 22) + 260)}" stroke="#9e9e9e" stroke-width="1.2"/>')
    if group:
        g0, g1, gl = group
        gx0, gx1 = xs[g0] - 85, xs[g1] + 85
        b.append(f'<rect x="{gx0}" y="{top - 36}" width="{gx1 - gx0}" height="{H - top + 6}" rx="10" fill="#f2f2f2" stroke="#9e9e9e" stroke-dasharray="3 3"/>')
        b.append(text((gx0 + gx1) / 2, top - 16, gl, 13, "bold", INK, "middle"))
    for k, labs, kind in parts:
        x = xs[k]
        b.append(f'<path d="M{x},{top + 24} V{H - 50}" stroke="#9e9e9e" stroke-dasharray="5 4"/>')
        if kind == "actor":
            b.append(f'<circle cx="{x}" cy="{top - 18}" r="6" fill="white" stroke="{BLACK}" stroke-width="1.3"/>'
                     f'<path d="M{x},{top - 12} v18 M{x - 10},{top - 4} h20 M{x},{top + 6} l-8,12 M{x},{top + 6} l8,12" stroke="{BLACK}" stroke-width="1.3" fill="none"/>')
            b.append(text(x, top + 34, labs[0], 12.5, "bold", INK, "middle"))
        else:
            w = max(tw(s, 12.5) for s in labs) + 22
            h = 22 + 15 * (len(labs) - 1)
            fill, line = (INT_FILL, INT_LINE) if kind == "box" else ("#f5f5f5", "#9e9e9e")
            b.append(f'<rect x="{x - w / 2}" y="{top}" width="{w}" height="{h}" fill="{fill}" stroke="{line}" stroke-width="1.3"/>')
            b.append(text(x, top + 11, labs[0], 12.5, "bold", INK, "middle", underline=True))
            for i, s in enumerate(labs[1:]):
                b.append(text(x, top + 26 + i * 15, s, 11.5, "normal", INK, "middle"))
    for k, a0, a1 in acts:
        x = xs[k]
        b.append(f'<rect x="{x - 6}" y="{a0}" width="12" height="{a1 - a0}" fill="white" stroke="#9e9e9e" stroke-width="1.3"/>')
    for fr, ye in frames:
        y0 = fr["y"]
        b.append(f'<rect x="{40 + 14 * fr["d"]}" y="{y0 - 12}" width="{W - 80 - 28 * fr["d"]}" height="{ye - y0 + 12}" fill="none" stroke="{BLACK}" stroke-width="1.1"/>')
        for i, (ly, lab, tag) in enumerate(fr["labels"]):
            if i == 0:
                tag_w = tw(tag, 12) + 22
                b.append(f'<path d="M{40 + 14 * fr["d"]},{y0 - 12} h{tag_w} v14 l-8,8 h-{tag_w - 8} z" fill="white" stroke="{BLACK}"/>' + text(48 + 14 * fr["d"], y0 - 1, tag, 12, "bold"))
                b.append(f'<rect x="{48 + 14 * fr["d"] + tag_w}" y="{y0 - 9}" width="{tw(lab, 12) + 16:.1f}" height="16" fill="white"/>' + text(52 + 14 * fr["d"] + tag_w, y0 - 1, f"[{lab}]", 12, "normal", INK, "start", italic=True))
            else:
                b.append(f'<path d="M{40 + 14 * fr["d"]},{ly - 8} H{W - 40 - 14 * fr["d"]}" stroke="{BLACK}" stroke-dasharray="6 4"/>')
                b.append(f'<rect x="{46 + 14 * fr["d"]}" y="{ly - 2}" width="{tw(lab, 12) + 16:.1f}" height="16" fill="white"/>' + text(50 + 14 * fr["d"], ly + 6, f"[{lab}]", 12, "normal", INK, "start", italic=True))
    return svg(W, H, b + body)


SEQ_PARTS_LOAD = [("user", ["Admin / CDM"], "actor"), ("ui", ["BSS Data Setup UI"], "box"), ("api", ["BSS Data Setup API"], "box"),
                  ("sch", ["Scheduler", "(in the API)"], "box"), ("db", ["Aurora MySQL", "(BSS setup schema)"], "box"),
                  ("bpl", ["BPL Plan API"], "box"), ("s3", ["S3"], "box"), ("msk", ["DCP Event Bus", "(MSK)"], "box")]


def seq_load():
    return sequence("Sequence 1 – Create a setup and load BPL plans (Phase 01)", SEQ_PARTS_LOAD, [
        ("m", "user", "ui", "Create setup"), ("on", "user"), ("on", "ui"),
        ("m", "ui", "api", "POST /v1/setups"), ("on", "api"),
        ("m", "api", "db", "Check the window is open; save request"),
        ("r", "api", "ui", "201 Pending (409 if already open)"), ("off", "api"),
        ("r", "ui", "user", "Show setup: Pending"), ("off", "ui"), ("off", "user"),
        ("note", "Scheduler runs every 5 minutes; only one node holds the run lock", "api", "db"),
        ("m", "sch", "db", "Take oldest Pending; set In progress"), ("on", "sch"),
        ("m", "sch", "bpl", "Get plans, carriers, benefit types"), ("on", "bpl"),
        ("r", "bpl", "sch", "Return plans"), ("off", "bpl"),
        ("s", "sch", "Validate the full response"),
        ("alt", "BPL unavailable or response invalid (E1)"),
        ("m", "sch", "db", "Set Failed with the cause; nothing loaded"),
        ("m", "sch", "msk", "Publish hw-bss-setup-failed"),
        ("else", "Response valid"),
        ("m", "sch", "s3", "Store snapshot and SHA-256"),
        ("s", "sch", "Sort: new, continuing, renamed, going away"),
        ("m", "sch", "db", "One transaction: save new plans (hidden)"),
        ("m", "sch", "db", "Run intake checks; set Phase 02"),
        ("end",), ("off", "sch"),
    ], group=("api", "sch", "DCP · api-bs-hw-bss-datasetup"))


def seq_phase():
    parts = [("user", ["CDM / Business"], "actor"), ("ui", ["BSS Data Setup UI"], "box"), ("api", ["BSS Data Setup API"], "box"),
             ("val", ["Validation engine", "(in the API)"], "box"), ("db", ["Aurora MySQL", "(BSS setup schema)"], "box")]
    return sequence("Sequence 2 – Work a phase and complete it (Phases 02–04)", parts, [
        ("m", "user", "ui", "Edit one plan or a selection"), ("on", "user"), ("on", "ui"),
        ("m", "ui", "api", "PATCH /v1/plans (goingAway, or one plan)"), ("on", "api"),
        ("m", "api", "db", "Save changes and audit rows"),
        ("r", "api", "ui", "200 with updated rows"), ("off", "api"),
        ("m", "user", "ui", "Complete phase"),
        ("m", "ui", "api", "POST /v1/setups/{id}/transitions"), ("on", "api"),
        ("s", "api", "Check status and phase order"),
        ("m", "api", "val", "Run the phase checks"), ("on", "val"),
        ("m", "val", "db", "Read-only rule queries; save results"),
        ("r", "val", "api", "Results"), ("off", "val"),
        ("alt", "A blocking check fails (E2)"),
        ("r", "api", "ui", "422 with the failed checks"),
        ("r", "ui", "user", "Show what to fix"),
        ("else", "All blocking checks pass"),
        ("m", "api", "db", "Save phase complete; move to next phase"),
        ("alt", "Phase 04 completed", "opt"),
        ("m", "api", "val", "Full validation and comparison"),
        ("m", "api", "db", "Save fingerprint; Awaiting approval"),
        ("end",),
        ("r", "api", "ui", "200 with the new phase"),
        ("end",), ("off", "api"), ("off", "ui"), ("off", "user"),
    ], group=("api", "val", "DCP · api-bs-hw-bss-datasetup"), width=1080)


def seq_activate():
    parts = [("user", ["Reviewer"], "actor"), ("ui", ["BSS Data Setup UI"], "box"), ("api", ["BSS Data Setup API"], "box"),
             ("sch", ["Scheduler", "(in the API)"], "box"), ("db", ["Aurora MySQL", "(BSS setup schema)"], "box"),
             ("bpl", ["BPL Plan API"], "box"), ("msk", ["DCP Event Bus", "(MSK)"], "box"), ("con", ["Consumers"], "box")]
    return sequence("Sequence 3 – Approve, activate and reconcile (Phases 05–06)", parts, [
        ("m", "user", "ui", "Approve"), ("on", "user"), ("on", "ui"),
        ("m", "ui", "api", "POST .../transitions APPROVE"), ("on", "api"),
        ("s", "api", "Check role; reviewer is not the requester"),
        ("m", "api", "bpl", "Get current plans"), ("on", "bpl"),
        ("r", "bpl", "api", "Return plans"), ("off", "bpl"),
        ("alt", "BPL changed since the load"),
        ("r", "api", "ui", "409: an Admin re-pulls first"),
        ("else", "BPL unchanged"),
        ("m", "api", "db", "Save approver and fingerprint; Activating"),
        ("r", "api", "ui", "202 Accepted"),
        ("end",), ("off", "api"), ("off", "ui"), ("off", "user"),
        ("note", "Scheduler picks up Activating setups under the run lock", "api", "db"),
        ("m", "sch", "db", "Recompute fingerprint; must match"), ("on", "sch"),
        ("m", "sch", "db", "One transaction: end going-away plans, apply names, set activated"),
        ("alt", "Fingerprint differs or the transaction fails (E4)"),
        ("m", "sch", "db", "Roll back; set Failed"),
        ("m", "sch", "msk", "Publish hw-bss-setup-failed"),
        ("else", "Activated"),
        ("m", "sch", "msk", "Publish hw-bss-setup-activated"), ("on", "msk"),
        ("m", "msk", "con", "Deliver event"), ("off", "msk"), ("on", "con"),
        ("m", "con", "api", "GET /plans (active plans only)"), ("off", "con"),
        ("m", "sch", "db", "Reconcile with approved; save report; Completed"),
        ("m", "sch", "msk", "Publish hw-bss-setup-completed"),
        ("end",), ("off", "sch"),
    ], group=("api", "sch", "DCP · api-bs-hw-bss-datasetup"))


def seq_exceptions():
    parts = [("user", ["Admin"], "actor"), ("ui", ["BSS Data Setup UI"], "box"), ("api", ["BSS Data Setup API"], "box"),
             ("db", ["Aurora MySQL", "(BSS setup schema)"], "box"), ("bpl", ["BPL Plan API"], "box"), ("s3", ["S3"], "box")]
    return sequence("Sequence 4 – Retry, cancel and re-pull (Admin)", parts, [
        ("m", "user", "ui", "Retry, cancel or re-pull"), ("on", "user"), ("on", "ui"),
        ("m", "ui", "api", "POST .../transitions {event}"), ("on", "api"),
        ("alt", "RETRY after a failed load (E1)"),
        ("m", "api", "db", "Remove this setup's plans; attempt + 1; Pending"),
        ("else", "RETRY after a failed activation (E4)"),
        ("m", "api", "db", "Set Activating; scheduler runs activation again"),
        ("else", "CANCEL (before activation)"),
        ("m", "api", "db", "One transaction: remove new plans; Cancelled"),
        ("m", "api", "db", "Build cancel report from the audit log"),
        ("else", "RE_PULL (BPL changed after the load)"),
        ("m", "api", "bpl", "Get plans (under the run lock)"), ("on", "bpl"),
        ("r", "bpl", "api", "Return plans"), ("off", "bpl"),
        ("s", "api", "Compare with the stored snapshot"),
        ("m", "api", "db", "Apply differences; keep unchanged work; Phase 03"),
        ("m", "api", "s3", "Replace the snapshot"),
        ("end",),
        ("r", "api", "ui", "200 with the new status"), ("off", "api"),
        ("r", "ui", "user", "Show status"), ("off", "ui"), ("off", "user"),
    ], group=("api", "api", "DCP"))


def main(outdir):
    files = {
        "e2e-conceptual-solution.svg": conceptual(),
        "e2e-logical-current-state.svg": logical_current(),
        "e2e-logical-future-state.svg": logical_future(),
        "tdd-component-diagram.svg": component(),
        "tdd-sequence-1-create-and-load.svg": seq_load(),
        "tdd-sequence-2-complete-phase.svg": seq_phase(),
        "tdd-sequence-3-approve-and-activate.svg": seq_activate(),
        "tdd-sequence-4-retry-cancel-repull.svg": seq_exceptions(),
    }
    for name, content in files.items():
        with open(os.path.join(outdir, name), "w", encoding="utf-8") as f:
            f.write(content)
        print("written", name)


if __name__ == "__main__":
    main(sys.argv[1])
