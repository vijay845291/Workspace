"""Generate the TN-III Q1 demo data set (work order WO-08).

One seeded random generator writes three files, so the same seed always gives byte-identical output:
  900-demo-seed.sql             the live 2026 plan year of TN-III Q1 (Liquibase formatted SQL, context "demo")
  mock-bpl/TN-III_Q1.json       the mock BPL response for the TN-III Q1 2027 setup
  mock-bpl/SCENARIO-Q1-2027.md  what the user should see at each phase of that setup

Usage (from any folder):  python -I tools/generate_demo_seed.py [--seed N]
Standard library only. Facts followed: PRD BR-01..BR-15 and Appendix A, schema db/changelog/001-004,
plan codes unique per quarter with the quarter digit after the dash (mock-bpl/README.md).
"""
from __future__ import annotations

import argparse
import json
import random
from collections import defaultdict
from dataclasses import dataclass, field
from datetime import date, timedelta
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RESOURCES = ROOT / "apps/api-bs-hw-bss-datasetup/src/main/resources"
SEED_SQL = RESOURCES / "db/changelog/900-demo-seed.sql"
BPL_JSON = RESOURCES / "mock-bpl/TN-III_Q1.json"
SHEET = RESOURCES / "mock-bpl/SCENARIO-Q1-2027.md"

QUARTER = "Q1"
OPEN_END = "9999-12-31"
PY2025, PY2026, START_2027 = "2025-01-01", "2026-01-01", "2027-01-01"
END_2025, END_2026 = "2025-12-31", "2026-12-31"
SINCE = "2020-01-01"
BATCH = 200

STATES = ("CA", "CO", "MD", "VA", "NY", "NJ", "TX", "IL", "FL", "GA", "PA", "WA", "AZ", "MA", "NC")
SPLIT_REGIONS = {"CA": ("CA-N", "CA-S"), "FL": ("FL-N", "FL-S"), "PA": ("PA-W", "PA-C", "PA-E")}

MED_TIERS = (("Platinum", (0, 250, 500)), ("Gold", (500, 750, 1000, 1500)),
             ("Silver", (1750, 2000, 2500, 3000, 3500)), ("Bronze", (4500, 5000, 6000, 7000)))
MED_TIERS_NEW_IN_2027 = (("Gold", (1250,)), ("Silver", (2250, 2750)), ("Bronze", (5500, 6500)))
HSA_METALS = ("Silver", "Bronze")
DEN_MAXIMA, DEN_MAXIMA_NEW = (1000, 1500, 2000, 2500, 3000), (1250, 1750)
VSP_ALLOWANCES, EYEMED_ALLOWANCES, VIS_ALLOWANCES_NEW = (130, 150, 200), (100, 130, 150, 200), (175,)


@dataclass(frozen=True)
class Network:
    label: str
    category: str
    code: str


@dataclass(frozen=True)
class Product:
    network: Network
    level: str
    level_code: str
    rank: int  # orders plans by richness: metal for MED, annual maximum or allowance otherwise


@dataclass(frozen=True)
class Carrier:
    id: int | None
    name: str
    bpl: str
    short: str
    prefix: str
    hq: str
    brand: str
    benefit_type: str
    networks: tuple
    plans_per_state: tuple  # (state, number of plans)
    restriction: str | None = None
    former_name: tuple | None = None  # (name, last day it was used)
    catalogue_size: int | None = None  # multi-state carriers offer one catalogue of products across their states

    @property
    def multi_state(self) -> bool:
        return len(self.plans_per_state) > 1 or self.id is None


@dataclass
class Plan:
    code: str
    carrier: Carrier
    product: Product | None
    situs: str
    name: str
    base_code: str
    base_desc: str
    benefit_type: str
    category: str
    regions: list
    effective: str = PY2026
    end: str = OPEN_END
    associated: str | None = None
    widely_available: bool = True
    bundle_exclusive: bool = False
    former_name: str | None = None


def nets(*rows):
    return tuple(Network(*r) for r in rows)


KAISER = nets(("HMO", "HMO", "HMO"), ("Deductible HMO", "HMO", "DHMO"), ("HSA HMO", "HSA", "HSA"), ("Added Choice POS", "POS", "POS"))
UHC = nets(("Choice Plus PPO", "PPO", "CPP"), ("Core EPO", "EPO", "CORE"), ("Navigate HMO", "HMO", "NAV"), ("Choice Plus HSA", "HSA", "HSA"))
AETNA = nets(("Open Choice PPO", "PPO", "OC"), ("Select HMO", "HMO", "SEL"), ("Open Access EPO", "EPO", "OA"), ("Choice POS II HSA", "HSA", "HSA"))
BLUE_SHIELD = nets(("Full PPO", "PPO", "PPO"), ("Access+ HMO", "HMO", "ACC"), ("Trio HMO", "HMO", "TRIO"), ("PPO Savings HSA", "HSA", "HSA"))
CIGNA = nets(("Open Access Plus", "PPO", "OAP"), ("LocalPlus", "EPO", "LP"), ("Connect HMO", "HMO", "CON"), ("HSA Open Access Plus", "HSA", "HSA"))
OSCAR = nets(("Simple EPO", "EPO", "SEPO"), ("Classic HMO", "HMO", "CHMO"), ("Saver HSA", "HSA", "HSA"))
DELTA = nets(("PPO Basic", "DPPO", "PB"), ("PPO Plus Premier", "DPPO", "PPP"), ("DeltaCare USA", "DHMO", "DC"))
GUARDIAN = nets(("DentalGuard Preferred", "DPPO", "DGP"), ("DentalGuard Alliance", "DPPO", "DGA"), ("Managed DentalGuard", "DHMO", "MDG"))
METLIFE = nets(("PDP Plus", "DPPO", "PDP"), ("PDP High", "DPPO", "PDPH"), ("SafeGuard DHMO", "DHMO", "SG"))
VSP = nets(("Choice", "VIS", "CH"), ("Signature", "VIS", "SIG"), ("Enhanced", "VIS", "ENH"))
EYEMED = nets(("Insight", "VIS", "INS"), ("Select", "VIS", "SEL"), ("Bright", "VIS", "BRT"))
VISION_PLUS = Network("Vision Plus", "VIS", "VPLUS")


def each(states, n):
    return tuple((s, n) for s in states)


CARRIERS = (
    Carrier(1, "Kaiser California", "Kaiser Permanente", "KPCA", "KP", "CA", "Kaiser CA", "MED", KAISER, (("CA", 50),), "CA_ONLY"),
    Carrier(2, "Kaiser Colorado", "Kaiser Permanente", "KPCO", "KP", "CO", "Kaiser CO", "MED", KAISER, (("CO", 35),), "CO_ONLY"),
    Carrier(3, "Kaiser Mid-Atlantic", "Kaiser Permanente", "KPMA", "KP", "MD", "Kaiser Mid-Atlantic", "MED", KAISER,
            (("MD", 25), ("VA", 20)), "MD_VA_ONLY", ("Kaiser Mid-Atlantic States", "2024-12-31"), 40),
    Carrier(4, "UnitedHealthcare New York", "UnitedHealthcare", "UHNY", "UH", "NY", "UHC NY", "MED", UHC, (("NY", 55),), "NY_ONLY",
            ("UHC of New York", "2023-12-31")),
    Carrier(5, "UnitedHealthcare New Jersey", "UnitedHealthcare", "UHNJ", "UH", "NJ", "UHC NJ", "MED", UHC, (("NJ", 45),), "NJ_ONLY"),
    Carrier(6, "UnitedHealthcare Texas", "UnitedHealthcare", "UHTX", "UH", "TX", "UHC TX", "MED", UHC, (("TX", 45),), "TX_ONLY"),
    Carrier(7, "Aetna Texas", "Aetna", "AETX", "AE", "TX", "Aetna TX", "MED", AETNA, (("TX", 50),), "TX_ONLY"),
    Carrier(8, "Aetna Illinois", "Aetna", "AEIL", "AE", "IL", "Aetna IL", "MED", AETNA, (("IL", 45),), "IL_ONLY"),
    Carrier(9, "Blue Shield of California", "Blue Shield of California", "BSCA", "BS", "CA", "Blue Shield CA", "MED", BLUE_SHIELD,
            (("CA", 50),), "CA_ONLY"),
    Carrier(10, "Cigna", "Cigna", "CIGN", "CI", "CT", "Cigna", "MED", CIGNA,
            each(("CO", "FL", "GA", "PA", "WA", "AZ", "MA", "NC", "TX", "IL"), 26), None, None, 50),
    Carrier(11, "Delta Dental", "Delta Dental", "DELT", "DD", "CA", "Delta Dental", "DEN", DELTA, each(STATES, 5)),
    Carrier(12, "Guardian", "Guardian", "GUAR", "GD", "NY", "Guardian", "DEN", GUARDIAN,
            each(("NY", "NJ", "PA", "MA", "FL", "GA", "NC", "TX", "IL", "AZ"), 5)),
    Carrier(13, "MetLife", "MetLife", "METL", "ML", "NY", "MetLife", "DEN", METLIFE,
            each(("CA", "NY", "NJ", "TX", "IL", "FL", "WA", "CO", "MD", "VA"), 5), None, ("Metropolitan Life", "2021-12-31")),
    Carrier(14, "VSP", "VSP", "VSPV", "VS", "CA", "VSP", "VIS", VSP, each(STATES, 5)),
    Carrier(15, "EyeMed", "EyeMed", "EYEM", "EM", "OH", "EyeMed", "VIS", EYEMED,
            each(("CA", "CO", "NY", "NJ", "TX", "IL", "FL", "GA", "PA", "AZ", "MA", "NC"), 5)),
)
BY_ID = {c.id: c for c in CARRIERS}
OSCAR_HEALTH = Carrier(None, "Oscar Health", "Oscar Health", "OSCR", "OS", "NY", "Oscar", "MED", OSCAR, ())
KAISER_GEORGIA = Carrier(None, "Kaiser Georgia", "Kaiser Permanente", "KPGA", "KP", "GA", "Kaiser", "MED", KAISER, ())

BENEFIT_TYPES = (("MED", "Medical"), ("DEN", "Dental"), ("VIS", "Vision"), ("LIFE", "Basic Life"), ("STD", "Short-Term Disability"),
                 ("LTD", "Long-Term Disability"), ("ACC", "Accident"), ("CI", "Critical Illness"), ("HI", "Hospital Indemnity"))
NEW_BENEFIT_TYPE = ("VIS2", "Vision Plus")

# ZIP availability for the carriers whose BPL carrier maps to several offering carriers (drives AVAILABILITY_STATE)
AVAILABILITY = {
    1: (("94105", "San Francisco", "CA"), ("90012", "Los Angeles", "CA"), ("95814", "Sacramento", "CA"), ("92101", "San Diego", "CA"),
        ("95112", "Santa Clara", "CA")),
    2: (("80202", "Denver", "CO"), ("80903", "El Paso", "CO"), ("80302", "Boulder", "CO")),
    3: (("20850", "Montgomery", "MD"), ("21201", "Baltimore City", "MD"), ("22201", "Arlington", "VA"), ("23219", "Richmond City", "VA")),
    4: (("10001", "New York", "NY"), ("11201", "Kings", "NY"), ("14604", "Monroe", "NY"), ("12207", "Albany", "NY")),
    5: (("07102", "Essex", "NJ"), ("08608", "Mercer", "NJ"), ("07302", "Hudson", "NJ")),
}


class Codes:
    """Plan codes per prefix; the first digit after the dash is the quarter (1 = TN-III Q1)."""

    def __init__(self):
        self.next = defaultdict(lambda: 1)

    def take(self, prefix: str) -> str:
        n = self.next[prefix]
        self.next[prefix] += 1
        return f"{prefix}-1{n:03d}"


# ---------------------------------------------------------------- products and plans

def med_products(networks, tiers):
    rank = {"Platinum": 4, "Gold": 3, "Silver": 2, "Bronze": 1}
    return [Product(n, f"{metal} {d}", f"{metal[0]}{d}", rank[metal])
            for n in networks for metal, deds in tiers if n.category != "HSA" or metal in HSA_METALS for d in deds]


def amount_products(networks, amounts):
    return [Product(n, str(a), str(a), a) for n in networks for a in amounts]


def catalogue(c: Carrier, new_in_2027=False):
    if c.benefit_type == "MED":
        return med_products(c.networks, MED_TIERS_NEW_IN_2027 if new_in_2027 else MED_TIERS)
    if c.benefit_type == "DEN":
        return amount_products(c.networks, DEN_MAXIMA_NEW if new_in_2027 else DEN_MAXIMA)
    allowances = VIS_ALLOWANCES_NEW if new_in_2027 else (EYEMED_ALLOWANCES if c.short == "EYEM" else VSP_ALLOWANCES)
    return amount_products(c.networks, allowances)


def regions_for(state, rng):
    if state not in SPLIT_REGIONS:
        return [(state, None, True)]
    parts = SPLIT_REGIONS[state]
    chosen = sorted(rng.sample(parts, rng.choice((1, 1, 2))), key=parts.index)
    if chosen == ["CA-N"] and rng.random() < 0.25:
        return [("CA-N", "SF", True)]
    return [(r, None, i == 0) for i, r in enumerate(chosen)]


def every_region():
    return [(r, None, True) for s in STATES for r in SPLIT_REGIONS.get(s, (s,))]


def make_plan(codes, c: Carrier, p: Product, state, rng, benefit_type=None):
    desc = f"{c.brand} {p.network.label} {p.level}"
    return Plan(code=codes.take(c.prefix), carrier=c, product=p, situs=state,
                name=f"{desc} - {state}" if c.multi_state else desc,
                base_code=f"B-{c.short}-{p.network.code}-{p.level_code}", base_desc=desc,
                benefit_type=benefit_type or c.benefit_type, category=p.network.category, regions=regions_for(state, rng))


def dependent_of(codes, main: Plan) -> Plan:
    return Plan(code=codes.take(main.carrier.prefix), carrier=main.carrier, product=main.product, situs=main.situs,
                name=main.name.replace(main.base_desc, main.base_desc + " Dependent", 1),
                base_code=main.base_code + "-D", base_desc=main.base_desc + " Dependent", benefit_type=main.benefit_type,
                category="DEP", regions=list(main.regions), effective=main.effective, associated=main.code)


def by_rank(products):
    return sorted(products, key=lambda p: (p.network.code, p.rank, p.level))


def live_plans(rng, codes):
    """Every plan of the 2026 plan year, plus the plans that ended with 2025 (history)."""
    plans = []
    for c in CARRIERS:
        offered = catalogue(c)
        if c.catalogue_size:
            offered = rng.sample(offered, c.catalogue_size)
        for state, n in c.plans_per_state:
            for p in by_rank(rng.sample(offered, n)):
                plan = make_plan(codes, c, p, state, rng)
                plan.effective = PY2025 if rng.random() < 0.65 else PY2026
                plans.append(plan)
    for plan in rng.sample([p for p in plans if p.effective == PY2025], 15):
        plan.former_name = plan.name + " Classic"
    mains = sorted(rng.sample([p for p in plans if p.benefit_type == "MED" and p.category in ("PPO", "EPO", "HSA", "POS")], 40),
                   key=lambda p: p.code)
    plans += [dependent_of(codes, m) for m in mains]
    plans += life_and_disability_plans(codes)
    plans += plans_ended_in_2025(rng, codes, plans)
    return plans, {m.code for m in mains}


LIFE_AND_DISABILITY = (("LIFE", "Basic Life 1x Salary"), ("LIFE", "Basic Life 2x Salary"), ("LIFE", "Basic Life Flat 50000"),
                       ("STD", "Short-Term Disability 60%"), ("STD", "Short-Term Disability 66.67%"), ("STD", "Short-Term Disability NY DBL"),
                       ("LTD", "Long-Term Disability 60%"), ("LTD", "Long-Term Disability 50%"), ("LTD", "Long-Term Disability 66.67% Buy-Up"))


def life_and_disability_plans(codes):
    metlife = BY_ID[13]
    plans = []
    for i, (bt, label) in enumerate(LIFE_AND_DISABILITY, 1):
        name = f"MetLife {label}"
        plans.append(Plan(code=codes.take(metlife.prefix), carrier=metlife, product=None, situs="NY", name=name,
                          base_code=f"B-METL-{bt}-{i}", base_desc=name, benefit_type=bt, category=bt, regions=every_region(),
                          effective=PY2025))
    return plans


def plans_ended_in_2025(rng, codes, plans):
    used = {(p.carrier.id, p.situs, p.product) for p in plans}
    ended = []
    for cid in (2, 5, 7, 9):
        c = BY_ID[cid]
        state = c.plans_per_state[0][0]
        for p in rng.sample([p for p in catalogue(c) if (cid, state, p) not in used], 3):
            plan = make_plan(codes, c, p, state, rng)
            plan.effective, plan.end = PY2025, END_2025
            plan.base_code += "-25"
            ended.append(plan)
    return ended


# ---------------------------------------------------------------- base plans and bundles

@dataclass
class Base:
    code: str
    carrier: Carrier
    benefit_type: str
    rank: int
    members: list = field(default_factory=list)

    @property
    def first_effective(self):
        return min(p.effective for p in self.members)


def bases_of(plans):
    bases = {}
    for p in plans:
        if p.end != OPEN_END or p.category == "DEP" or p.product is None:
            continue
        bases.setdefault(p.base_code, Base(p.base_code, p.carrier, p.benefit_type, p.product.rank)).members.append(p)
    return bases


BUNDLES = ((1, "Q1 Low", "STATIC", PY2025), (2, "Q1 Medium", "STATIC", PY2025), (3, "Q1 High", "STATIC", PY2025),
           (4, "Q1 Custom - Technology", "CUSTOM", PY2026), (5, "TN-III Full Exchange", "FULL_EXCHANGE", PY2025))

LEVELS = {  # bundle -> benefit type -> ranks it offers (MED metal rank, DEN annual maximum, VIS allowance)
    1: {"MED": (1, 2), "DEN": (1000, 1500), "VIS": (100, 130)},
    2: {"MED": (2, 3), "DEN": (1500, 2000, 2500), "VIS": (150,)},
    3: {"MED": (3, 4), "DEN": (2500, 3000), "VIS": (200,)},
}


def bundle_members(rng, bases):
    ordered = sorted(bases.values(), key=lambda b: b.code)
    members = {5: list(ordered)}
    for bundle, levels in LEVELS.items():
        chosen = [b for b in ordered if b.benefit_type in ("DEN", "VIS") and b.rank in levels[b.benefit_type]]
        med = [b for b in ordered if b.benefit_type == "MED" and b.rank in levels["MED"]]
        members[bundle] = sorted(chosen + rng.sample(med, int(len(med) * 0.4)), key=lambda b: b.code)
    med = [b for b in ordered if b.benefit_type == "MED" and b.carrier.id in (1, 4, 9, 10)]
    other = [b for b in ordered if b.benefit_type in ("DEN", "VIS")]
    members[4] = sorted(rng.sample(med, 30) + rng.sample(other, 7), key=lambda b: b.code)
    return members


def mark_bundle_exclusive(rng, members):
    """Ten plans of the custom bundle are offered through that bundle only."""
    sole = [b for b in members[4] if b.benefit_type == "MED" and len(b.members) == 1]
    exclusive = {b.code for b in rng.sample(sole, 10)}
    for b in members[4]:
        if b.code in exclusive:
            b.members[0].bundle_exclusive, b.members[0].widely_available = True, False
    for bundle in members:
        if bundle != 4:
            members[bundle] = [b for b in members[bundle] if b.code not in exclusive]


# ---------------------------------------------------------------- the 2027 scenario

@dataclass
class Scenario:
    carrier_change: dict = field(default_factory=dict)   # code -> new BPL carrier
    going_away: list = field(default_factory=list)
    renamed: dict = field(default_factory=dict)          # code -> new name
    attribute: dict = field(default_factory=dict)        # code -> (field, old, new)
    new: dict = field(default_factory=lambda: defaultdict(list))  # group -> plans


CATEGORY_CHANGES = {("MED", "PPO"): "EPO", ("MED", "EPO"): "PPO", ("MED", "HMO"): "POS", ("MED", "POS"): "HMO",
                    ("DEN", "DPPO"): "DHMO", ("DEN", "DHMO"): "DPPO"}
RENAME_WORDS = ("Advantage", "Select", "Plus")


def sample_sorted(rng, items, n):
    return sorted(rng.sample(sorted(items, key=lambda p: p.code), n), key=lambda p: p.code)


def choose_changes(rng, plans, mains, bases):
    s = Scenario()
    pool = [p for p in plans if p.end == OPEN_END and p.benefit_type in ("MED", "DEN", "VIS") and p.category != "DEP"
            and p.code not in mains and not p.bundle_exclusive]
    for cid, to in ((12, "MetLife"), (15, "VSP")):
        for p in sample_sorted(rng, [p for p in pool if p.carrier.id == cid], 5):
            s.carrier_change[p.code] = to
    pool = [p for p in pool if p.code not in s.carrier_change]

    staying = {code: len(b.members) for code, b in bases.items()}
    shared = [p for p in pool if staying[p.base_code] > 1]
    rng.shuffle(shared)
    for p in shared:
        if len(s.going_away) == 45:
            break
        if staying[p.base_code] > 1:
            staying[p.base_code] -= 1
            s.going_away.append(p)
    sole = [p for p in pool if staying[p.base_code] == 1 and len(bases[p.base_code].members) == 1 and p.carrier.id <= 9]
    s.going_away += rng.sample(sorted(sole, key=lambda p: p.code), 5)
    s.going_away.sort(key=lambda p: p.code)
    gone = {p.code for p in s.going_away}
    pool = [p for p in pool if p.code not in gone]

    for i, p in enumerate(sample_sorted(rng, pool, 40)):
        word = RENAME_WORDS[i % len(RENAME_WORDS)]
        s.renamed[p.code] = p.name.replace(p.base_desc, f"{p.base_desc} {word}", 1)
    pool = [p for p in pool if p.code not in s.renamed]

    for p in sample_sorted(rng, [p for p in pool if (p.benefit_type, p.category) in CATEGORY_CHANGES], 6):
        s.attribute[p.code] = ("category", p.category, CATEGORY_CHANGES[(p.benefit_type, p.category)])
    movable = [p for p in pool if p.code not in s.attribute and len(p.carrier.plans_per_state) > 1]
    for p in sample_sorted(rng, movable, 4):
        others = [st for st, _ in p.carrier.plans_per_state if st != p.situs]
        s.attribute[p.code] = ("situs", p.situs, rng.choice(others))
    return s


def new_plans(rng, codes, plans, s: Scenario):
    offered = {(p.carrier.short, p.situs, p.product) for p in plans if p.end == OPEN_END}
    catalogue_of = {}
    for p in plans:
        if p.product is not None and p.end == OPEN_END:
            catalogue_of.setdefault(p.carrier.short, set()).add(p.product)

    def reuse(c, n, states=None):
        known = by_rank(catalogue_of[c.short])
        options = [(st, p) for st, _ in c.plans_per_state if states is None or st in states
                   for p in known if (c.short, st, p) not in offered]
        made = [make_plan(codes, c, p, st, rng) for st, p in sorted(rng.sample(options, n), key=lambda x: (x[0], x[1].level_code))]
        offered.update((c.short, m.situs, m.product) for m in made)
        return made

    def fresh(c, n, states, products=None):
        options = [(st, p) for st in states for p in (products or catalogue(c, new_in_2027=True)) if (c.short, st, p) not in offered]
        made = [make_plan(codes, c, p, st, rng) for st, p in sorted(rng.sample(options, n), key=lambda x: (x[0], x[1].level_code))]
        offered.update((c.short, m.situs, m.product) for m in made)
        return made

    cigna, states_of = BY_ID[10], (lambda c: [st for st, _ in c.plans_per_state])
    single = reuse(cigna, 19) + fresh(cigna, 19, states_of(cigna)) + fresh(BY_ID[9], 8, ["CA"])
    single += reuse(BY_ID[11], 10) + reuse(BY_ID[12], 3) + fresh(BY_ID[12], 3, states_of(BY_ID[12]))
    single += reuse(BY_ID[13], 5) + reuse(BY_ID[14], 6) + reuse(BY_ID[15], 3) + fresh(BY_ID[15], 2, states_of(BY_ID[15]))
    for main in sample_sorted(rng, [p for p in single if p.carrier.id == 10 and p.category in ("PPO", "HSA")], 2):
        dep = dependent_of(codes, main)
        dep.effective = START_2027
        single.append(dep)
    s.new["single"] = single

    several = fresh(BY_ID[1], 6, ["CA"]) + fresh(BY_ID[2], 4, ["CO"]) + reuse(BY_ID[3], 3, ["MD"])
    several += fresh(KAISER_GEORGIA, 2, ["GA"], catalogue(KAISER_GEORGIA))
    several += fresh(BY_ID[4], 3, ["NY"]) + fresh(BY_ID[5], 2, ["NJ"]) + fresh(BY_ID[6], 2, ["TX"])
    several += fresh(BY_ID[7], 2, ["TX"]) + fresh(BY_ID[8], 1, ["IL"])
    s.new["several"] = several

    s.new["brand_new"] = [p for st, n in (("TX", 4), ("FL", 4), ("GA", 3), ("NC", 2), ("AZ", 2))
                          for p in fresh(OSCAR_HEALTH, n, [st], catalogue(OSCAR_HEALTH))]
    vision_plus = Product(VISION_PLUS, "200", "200", 200)
    s.new["benefit_type"] = [make_plan(codes, BY_ID[14], vision_plus, st, rng, NEW_BENEFIT_TYPE[0]) for st in ("CA", "FL", "NY", "TX")]
    for group in s.new.values():
        for p in group:
            p.effective = START_2027


# ---------------------------------------------------------------- SQL writer

class Now:
    """Marks the audit timestamp column; written as CURRENT_TIMESTAMP."""


NOW = Now()
AUDIT = ("created_by", "created_at")


def literal(v):
    if v is None:
        return "NULL"
    if v is NOW:
        return "CURRENT_TIMESTAMP"
    if isinstance(v, bool):
        return "TRUE" if v else "FALSE"
    if isinstance(v, int):
        return str(v)
    return "'" + str(v).replace("'", "''") + "'"


class Sql:
    def __init__(self):
        self.lines = []
        self.counts = defaultdict(int)

    def changeset(self, name, comment, dbms=None):
        self.lines += ["", f"--changeset bss:900-demo-{name} context:demo" + (f" dbms:{dbms}" if dbms else ""), f"-- {comment}"]

    def insert(self, table, columns, rows):
        rows = [tuple(r) + ("migration", NOW) for r in rows]
        self.counts[table] += len(rows)
        cols = ", ".join(f"`{c}`" for c in tuple(columns) + AUDIT)
        for i in range(0, len(rows), BATCH):
            values = ",\n".join("  (" + ", ".join(literal(v) for v in r) + ")" for r in rows[i:i + BATCH])
            self.lines.append(f"INSERT INTO `{table}` ({cols}) VALUES\n{values};")

    def raw(self, statement):
        self.lines.append(statement)


def day_after(iso):
    return (date.fromisoformat(iso) + timedelta(days=1)).isoformat()


def write_seed(plans, bases, members):
    sql = Sql()
    sql.raw("--liquibase formatted sql\n\n-- GENERATED by tools/generate_demo_seed.py - do not edit by hand; change the generator and run it again.\n"
            "-- Demo data for local runs (context \"demo\"): TN-III Q1 with its 2026 plan year live (migrated, no setup requests,\n"
            "-- no renewal windows: an Admin opens each window explicitly, PRD FR-01). Tests use 901-test-seed.sql (context \"test\").")

    sql.changeset("reference", "Benefit types, offering carriers with name history, ZIP availability for the multi-carrier BPL carriers")
    sql.insert("benefit_type", ("benefit_type_code", "name", "display_sequence"), [(c, n, i) for i, (c, n) in enumerate(BENEFIT_TYPES, 1)])
    sql.insert("offering_carrier", ("id", "name", "bpl_carrier"), [(c.id, c.name, c.bpl) for c in CARRIERS])
    names = []
    for c in CARRIERS:
        if c.former_name:
            names += [(c.id, SINCE, c.former_name[1], c.former_name[0]), (c.id, day_after(c.former_name[1]), OPEN_END, c.name)]
        else:
            names.append((c.id, SINCE, OPEN_END, c.name))
    sql.insert("offering_carrier_name", ("offering_carrier_id", "effective_date", "end_date", "name"), names)
    sql.insert("offering_carrier_availability", ("offering_carrier_id", "postal_code", "county", "state_code", "effective_date", "end_date"),
               [(cid, z, county, st, SINCE, OPEN_END) for cid, rows in AVAILABILITY.items() for z, county, st in rows])

    sql.changeset("plans", "Plans of TN-III Q1 with name history, regions and exactly one base plan mapping each (BAS-03)")
    columns = ("offering_benefit_plan_code", "open_enrollment_quarter", "effective_date", "end_date", "name", "benefit_type_code",
               "associated_offering_benefit_plan_code", "offering_carrier_id", "situs", "plan_category_code", "is_widely_available",
               "is_bundle_exclusive")
    rows = lambda ps: [(p.code, QUARTER, p.effective, p.end, p.name, p.benefit_type, p.associated, p.carrier.id, p.situs, p.category,
                        p.widely_available, p.bundle_exclusive) for p in ps]
    sql.insert("offering_benefit_plan", columns, rows([p for p in plans if p.associated is None]))
    sql.insert("offering_benefit_plan", columns, rows([p for p in plans if p.associated is not None]))
    plan_names = []
    for p in plans:
        if p.former_name:
            plan_names += [(p.code, QUARTER, p.effective, p.former_name), (p.code, QUARTER, PY2026, p.name)]
        else:
            plan_names.append((p.code, QUARTER, p.effective, p.name))
    sql.insert("offering_benefit_plan_name", ("offering_benefit_plan_code", "open_enrollment_quarter", "effective_date", "name"), plan_names)
    sql.insert("offering_benefit_plan_regions", ("offering_benefit_plan_code", "region", "is_mandatory", "sub_region", "effective_date", "end_date"),
               [(p.code, r, m, sub, p.effective, p.end) for p in plans for r, sub, m in p.regions])
    sql.insert("offering_base_benefit_plan_mapping",
               ("base_benefit_plan_code", "offering_carrier_id", "offering_benefit_plan_code", "base_plan_description",
                "offering_plan_description", "effective_date", "end_date"),
               [(p.base_code, p.carrier.id, p.code, p.base_desc, p.name, p.effective, p.end) for p in plans])

    sql.changeset("cohort-rules", "Cohort Q1 with plan years 2025 and 2026, its rule set, flags, configs, carrier rules and primary links")
    sql.insert("cohort", ("id", "open_enrollment_quarter"), [(1, QUARTER)])
    sql.insert("cohort_plan_year", ("cohort_id", "start_date", "end_date"), [(1, PY2025, END_2025), (1, PY2026, END_2026)])
    sql.insert("offering_rule_set", ("id", "cohort_id", "effective_date", "end_date"), [(1, 1, PY2025, OPEN_END)])
    sql.insert("offering_rule_flag", ("offering_rule_set_id", "rule_key", "rule_value", "description", "effective_date", "end_date"),
               [(1,) + f for f in RULE_FLAGS])
    sql.insert("offering_rule_config", ("offering_rule_set_id", "config_key", "config_value", "description", "effective_date", "end_date"),
               [(1,) + c for c in RULE_CONFIGS])
    rules = carrier_rules(plans)
    sql.insert("carrier_rule", ("id", "offering_rule_set_id", "offering_carrier_id", "benefit_type_code", "effective_date", "end_date", "rule",
                                "restriction", "is_plan_deselection_available", "is_primary_carrier", "hq_state_code"), rules)
    rule_id = {(r[2], r[3]): r[0] for r in rules}
    sql.insert("carrier_rule_primary", ("carrier_rule_id", "primary_carrier_rule_id", "effective_date", "end_date"),
               [(rule_id[s], rule_id[p], PY2025, OPEN_END) for s, p in PRIMARY_LINKS])

    sql.changeset("bundles", "Bundles, cohort bundles, bundle plans (carrier + base plan + benefit type) and NAICS default bundles")
    sql.insert("bundle", ("id", "effective_date", "end_date", "name", "bundle_type"), [(i, eff, OPEN_END, n, t) for i, n, t, eff in BUNDLES])
    sql.insert("cohort_bundle", ("id", "cohort_id", "offering_rule_set_id", "bundle_id", "effective_date", "end_date"),
               [(i, 1, 1, i, eff, OPEN_END) for i, _, _, eff in BUNDLES])
    bundle_start = {i: eff for i, _, _, eff in BUNDLES}
    bundle_plans = [(bid, b.carrier.id, b.code, max(bundle_start[bid], b.first_effective), OPEN_END, b.benefit_type)
                    for bid in sorted(members) for b in members[bid]]
    bundle_plans += [(2, p.carrier.id, p.base_code, PY2025, END_2025, p.benefit_type) for p in plans if p.end == END_2025]
    sql.insert("bundle_plan", ("bundle_id", "offering_carrier_id", "base_benefit_plan_code", "effective_date", "end_date", "benefit_type_code"),
               bundle_plans)
    sql.insert("naics_default_bundle", ("cohort_bundle_id", "naics_code", "effective_date", "end_date"),
               [(cb, code, bundle_start[cb], OPEN_END) for code, cb in NAICS_DEFAULTS])

    sql.changeset("disability-supplements", "Disability options and option plans, bundle disability options, life and disability defaults, "
                                            "excess options and voluntary plan types")
    plan_code = {p.name: p.code for p in plans if p.benefit_type in ("LIFE", "STD", "LTD")}
    sql.insert("disability_option", ("id", "description", "effective_date", "end_date", "region", "is_standalone", "offered_group_type_code",
                                     "display_sequence"),
               [(i, d, PY2025, OPEN_END, region, standalone, None, i) for i, (d, region, standalone, _) in enumerate(DISABILITY_OPTIONS, 1)])
    option_plans = []
    for i, (_, _, _, linked) in enumerate(DISABILITY_OPTIONS, 1):
        for j, (label, paid_by_employee) in enumerate(linked):
            name = f"MetLife {label}"
            bt = "STD" if "Short-Term" in label else "LTD"
            short = label.replace("Short-Term Disability", "STD").replace("Long-Term Disability", "LTD")
            option_plans.append((i, bt, plan_code[name], name, short, paid_by_employee, j == 0, paid_by_employee))
    sql.insert("disability_option_plan", ("disability_option_id", "benefit_type_code", "offering_benefit_plan_code", "description",
                                          "short_description", "is_employee_paid", "is_primary_plan", "is_tax_free"), option_plans)
    sql.insert("bundle_disability_option", ("bundle_id", "disability_option_id", "effective_date", "end_date"),
               [(b, o, bundle_start[b], OPEN_END) for b, options in BUNDLE_DISABILITY_OPTIONS.items() for o in options])
    sql.insert("bundle_life_disability_default_plan", ("bundle_id", "effective_date", "end_date", "benefit_type_code", "offering_benefit_plan_code"),
               [(b, bundle_start[b], OPEN_END, bt, plan_code[f"MetLife {label}"]) for b, defaults in BUNDLE_DEFAULTS.items()
                for bt, label in defaults])
    sql.insert("benefit_supplement_excess_option", ("offering_rule_set_id", "option_code", "excess_option_description", "effective_date", "end_date"),
               [(1, code, d, PY2025, OPEN_END) for code, d in EXCESS_OPTIONS])
    sql.insert("benefit_supplement_voluntary_plan_type", ("offering_rule_set_id", "benefit_type_code", "description", "display_order",
                                                          "effective_date", "end_date"),
               [(1, bt, d, i, PY2025, OPEN_END) for i, (bt, d) in enumerate(VOLUNTARY_TYPES, 1)])

    sql.changeset("identity", "H2 does not move identity counters past explicit ids (MySQL does)", dbms="h2")
    for table, top in (("offering_carrier", len(CARRIERS)), ("cohort", 1), ("offering_rule_set", 1), ("carrier_rule", len(rules)),
                       ("bundle", len(BUNDLES)), ("cohort_bundle", len(BUNDLES)), ("disability_option", len(DISABILITY_OPTIONS))):
        sql.raw(f"ALTER TABLE `{table}` ALTER COLUMN `id` RESTART WITH {top + 1};")
    SEED_SQL.write_text("\n".join(sql.lines) + "\n", encoding="utf-8", newline="\n")
    return sql.counts


RULE_FLAGS = (
    ("ALLOW_DEPENDENT_PLANS", True, "Dependent plans can be offered", PY2025, OPEN_END),
    ("REQUIRE_MEDICAL", True, "A medical plan is required", PY2025, OPEN_END),
    ("ALLOW_HSA_PLANS", True, "HSA-qualified plans can be offered", PY2025, OPEN_END),
    ("ALLOW_MULTIPLE_MED_CARRIERS", True, "Clients can offer medical plans of more than one carrier", PY2025, OPEN_END),
    ("ALLOW_DENTAL_WITHOUT_MEDICAL", False, "Dental can be offered without medical", PY2025, OPEN_END),
    ("ALLOW_VISION_WITHOUT_MEDICAL", False, "Vision can be offered without medical", PY2025, OPEN_END),
    ("ALLOW_PLAN_DESELECTION", True, "Clients can deselect plans of a bundle", PY2025, OPEN_END),
    ("REQUIRE_LTD", True, "Long-term disability is required", PY2025, END_2025),
    ("REQUIRE_LTD", False, "Long-term disability is required", PY2026, OPEN_END),
    ("OFFER_VOLUNTARY_BENEFITS", True, "Voluntary plan types are offered", PY2026, OPEN_END),
)
RULE_CONFIGS = (
    ("MAX_EMPLOYEES", "100", "Largest group size", PY2025, OPEN_END),
    ("MIN_EMPLOYEES", "2", "Smallest group size", PY2025, OPEN_END),
    ("MIN_PARTICIPATION_PERCENT", "70", "Minimum medical participation", PY2025, OPEN_END),
    ("MIN_EMPLOYER_CONTRIBUTION_PERCENT", "50", "Minimum employer contribution to employee medical", PY2025, OPEN_END),
    ("MAX_MED_PLANS_PER_CLIENT", "6", "Most medical plans a client can offer", PY2025, OPEN_END),
    ("MAX_DEN_PLANS_PER_CLIENT", "3", "Most dental plans a client can offer", PY2025, OPEN_END),
    ("WAITING_PERIOD_MAX_DAYS", "90", "Longest benefits waiting period", PY2025, OPEN_END),
    ("ACA_FPL_AMOUNT", "15060", "ACA federal poverty level", PY2025, END_2025),
    ("ACA_FPL_AMOUNT", "15650", "ACA federal poverty level", PY2026, OPEN_END),
)
# (carrier id, benefit type) secondary -> primary, all in rule set 1 (RUL-06)
PRIMARY_LINKS = (((1, "MED"), (9, "MED")), ((2, "MED"), (10, "MED")), ((3, "MED"), (10, "MED")), ((6, "MED"), (7, "MED")),
                 ((12, "DEN"), (11, "DEN")), ((13, "DEN"), (11, "DEN")), ((15, "VIS"), (14, "VIS")))
NO_DESELECTION = {(1, "MED"), (2, "MED"), (3, "MED"), (13, "LTD")}


def carrier_rules(plans):
    used = sorted({(p.carrier.id, p.benefit_type) for p in plans if p.end == OPEN_END})
    primaries = {p for _, p in PRIMARY_LINKS} | {(4, "MED"), (5, "MED"), (8, "MED"), (13, "LIFE")}
    rows = []
    for i, (cid, bt) in enumerate(used, 1):
        c = BY_ID[cid]
        where = f"only for employees in {', '.join(st for st, _ in c.plans_per_state)}" if c.restriction else "in every state it serves"
        rows.append((i, 1, cid, bt, PY2025, OPEN_END, f"{c.name} {bt} plans offered {where}", c.restriction,
                     (cid, bt) not in NO_DESELECTION, (cid, bt) in primaries, c.hq))
    return rows


NAICS_DEFAULTS = (("541511", 4), ("541512", 4), ("518210", 4), ("513210", 4), ("541110", 3), ("541211", 3), ("621111", 3),
                  ("523940", 3), ("541611", 2), ("541330", 2), ("236220", 2), ("561320", 2), ("722511", 1), ("448140", 1),
                  ("561720", 1), ("812112", 1), ("62", 5), ("8134", 5))
DISABILITY_OPTIONS = (  # description, region, standalone, linked plans (label, paid by employee), primary first
    ("STD 60% and LTD 60%", "ALL", False, (("Short-Term Disability 60%", False), ("Long-Term Disability 60%", False))),
    ("LTD 60% only", "ALL", False, (("Long-Term Disability 60%", False),)),
    ("STD 66.67% and LTD 60%", "ALL", False, (("Short-Term Disability 66.67%", False), ("Long-Term Disability 60%", False))),
    ("LTD 60% with California state disability", "CA", False, (("Long-Term Disability 60%", False),)),
    ("STD and LTD with New York DBL", "NY", False, (("Short-Term Disability NY DBL", False), ("Long-Term Disability 60%", False))),
    ("STD and LTD with New Jersey TDI", "NJ", False, (("Short-Term Disability 60%", False), ("Long-Term Disability 60%", False))),
    ("Standalone LTD 50%", "ALL", True, (("Long-Term Disability 50%", False),)),
    ("LTD 66.67% employee buy-up", "ALL", False, (("Long-Term Disability 66.67% Buy-Up", True),)),
)
BUNDLE_DISABILITY_OPTIONS = {1: (2, 7), 2: (1, 2, 4, 5, 6), 3: (3, 4, 5, 6, 8), 4: (1, 3, 8), 5: (1, 2, 3, 4, 5, 6, 7, 8)}
BUNDLE_DEFAULTS = {
    1: (("LIFE", "Basic Life Flat 50000"), ("LTD", "Long-Term Disability 50%")),
    2: (("LIFE", "Basic Life 1x Salary"), ("STD", "Short-Term Disability 60%"), ("LTD", "Long-Term Disability 60%")),
    3: (("LIFE", "Basic Life 2x Salary"), ("STD", "Short-Term Disability 66.67%"), ("LTD", "Long-Term Disability 60%")),
    4: (("LIFE", "Basic Life 2x Salary"), ("STD", "Short-Term Disability 60%"), ("LTD", "Long-Term Disability 60%")),
    5: (("LIFE", "Basic Life 1x Salary"), ("STD", "Short-Term Disability 60%"), ("LTD", "Long-Term Disability 60%")),
}
EXCESS_OPTIONS = (("XS-LIFE-1X", "Excess life, 1x salary"), ("XS-LIFE-2X", "Excess life, 2x salary"),
                  ("XS-ADD-1X", "Excess AD&D, 1x salary"), ("XS-LTD-BUYUP", "LTD buy-up to 66.67%"))
VOLUNTARY_TYPES = (("ACC", "Voluntary accident"), ("CI", "Voluntary critical illness"), ("HI", "Voluntary hospital indemnity"),
                   ("LIFE", "Voluntary term life"))


# ---------------------------------------------------------------- the 2027 BPL response

def bpl_plan(p: Plan, *, name=None, carrier=None, situs=None, category=None):
    plan = {"planId": p.code, "planName": name or p.name, "benefitTypeCode": p.benefit_type, "carrierName": carrier or p.carrier.bpl,
            "situs": situs or p.situs, "planCategoryCode": category or p.category, "widelyAvailable": p.widely_available,
            "bundleExclusive": p.bundle_exclusive}
    if p.associated:
        plan["associatedPlanId"] = p.associated
    plan |= {"basePlanCode": p.base_code, "basePlanDescription": p.base_desc,
             "regions": [{"region": r, "subRegion": sub, "mandatory": m} for r, sub, m in p.regions]}
    return plan


def write_bpl(plans, s: Scenario):
    gone = {p.code for p in s.going_away}
    out = []
    for p in plans:
        if p.end != OPEN_END or p.code in gone:
            continue
        change = s.attribute.get(p.code)
        out.append(bpl_plan(p, name=s.renamed.get(p.code), carrier=s.carrier_change.get(p.code),
                            situs=change[2] if change and change[0] == "situs" else None,
                            category=change[2] if change and change[0] == "category" else None))
    out += [bpl_plan(p) for group in s.new.values() for p in group]
    out.sort(key=lambda x: x["planId"])
    used_types = {x["benefitTypeCode"] for x in out}
    types = [{"code": c, "name": n} for c, n in BENEFIT_TYPES + (NEW_BENEFIT_TYPE,) if c in used_types]
    carriers = [{"name": n} for n in sorted({x["carrierName"] for x in out})]
    payload = {"exchange": "TN-III", "quarter": QUARTER, "benefitTypes": types, "carriers": carriers, "plans": out}
    BPL_JSON.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8", newline="\n")
    return out


# ---------------------------------------------------------------- scenario sheet

def suggestion(p: Plan):
    if p.carrier.id is None:
        return "UNRESOLVED"
    siblings = [c for c in CARRIERS if c.bpl == p.carrier.bpl]
    if len(siblings) == 1:
        return "SINGLE_MAPPING"
    in_state = [c for c in siblings if any(st == p.situs for _, _, st in AVAILABILITY.get(c.id, ()))]
    return "AVAILABILITY_STATE" if len(in_state) == 1 else "UNRESOLVED"


def bun06_rows(bases, members, s: Scenario):
    """Bundle plans whose base plan has no plan left once the going-away plans are confirmed (BUN-06 in Phase 04)."""
    gone = {p.code for p in s.going_away}
    new_bases = {p.base_code for group in s.new.values() for p in group}
    empty = {code for code, b in bases.items() if all(m.code in gone for m in b.members) and code not in new_bases}
    names = {i: n for i, n, _, _ in BUNDLES}
    return [(names[bid], b.code, b.members[0].code) for bid in sorted(members) for b in members[bid] if b.code in empty]


def examples(codes, n=4):
    return ", ".join(sorted(codes)[:n])


def write_sheet(seed, plans, bases, members, s: Scenario, bpl):
    live = [p for p in plans if p.end == OPEN_END]
    new = [p for g in s.new.values() for p in g]
    unresolved = sorted(p.code for p in new if suggestion(p) == "UNRESOLVED")
    by_source = defaultdict(list)
    for p in new:
        by_source[suggestion(p)].append(p.code)
    bundled = {b.code for bid in members for b in members[bid]}
    no_bundle = sorted(p.code for p in new if p.base_code not in bundled)
    bun06 = bun06_rows(bases, members, s)
    continuing = len(live) - len(s.going_away) - len(s.renamed)
    count_change = (len(bpl) - len(live)) * 100 / len(live)
    several = s.new["several"]
    attr = lambda f: sorted(c for c, v in s.attribute.items() if v[0] == f)
    carrier_moves = ", ".join(f"{c} ({next(p.carrier.name for p in live if p.code == c)} to BPL carrier {to})"
                              for c, to in sorted(s.carrier_change.items()))

    rows = [
        ("Unchanged (continuing)", continuing - len(s.carrier_change) - len(s.attribute),
         examples(p.code for p in live if p.code not in s.renamed and p.code not in s.carrier_change and p.code not in s.attribute
                  and p not in s.going_away), "CONTINUING; nothing to do"),
        ("Renamed", len(s.renamed), examples(s.renamed), "CONTINUING_RENAMED; new name from 1 Jan 2027, old name kept in history"),
        ("Going away (missing from BPL)", len(s.going_away), examples(p.code for p in s.going_away),
         "GOING_AWAY proposals (PENDING); confirm or keep with a reason in Phase 03"),
        ("New, BPL carrier with one offering carrier", len(s.new["single"]), examples(p.code for p in s.new["single"]),
         "NEW; carrier filled in (SINGLE_MAPPING)"),
        ("New, BPL carrier with several offering carriers", len(several), examples(p.code for p in several),
         f"NEW; {sum(suggestion(p) == 'AVAILABILITY_STATE' for p in several)} AVAILABILITY_STATE, "
         f"{sum(suggestion(p) == 'UNRESOLVED' for p in several)} UNRESOLVED"),
        ("New, brand-new BPL carrier (Oscar Health)", len(s.new["brand_new"]), examples(p.code for p in s.new["brand_new"]),
         "NEW and UNRESOLVED; Phase 02 asks for an offering carrier (FND-02)"),
        (f"New benefit type ({NEW_BENEFIT_TYPE[0]} {NEW_BENEFIT_TYPE[1]})", len(s.new["benefit_type"]),
         examples(p.code for p in s.new["benefit_type"]), "NEW (SINGLE_MAPPING, VSP); benefit type shown as new in Phase 02"),
        ("Carrier change on a continuing plan", len(s.carrier_change), examples(s.carrier_change),
         "CONTINUING with no warning: gap against BR-15, see below"),
        ("Attribute change (category or situs)", len(s.attribute), examples(s.attribute), "CONTINUING with a BPL-05 warning"),
        ("New plans with a new base plan", len(no_bundle), examples(no_bundle), "Base plan reviewed in Phase 03; BUN-08 warning in Phase 05"),
    ]
    table = "\n".join(f"| {a} | {b} | {c} | {d} |" for a, b, c, d in rows)
    bun06_lines = "\n".join(f"| {b} | {base} | {code} |" for b, base, code in bun06)
    text = f"""# TN-III Q1 2027 demo scenario

Generated by `tools/generate_demo_seed.py --seed {seed}` together with `db/changelog/900-demo-seed.sql` and `TN-III_Q1.json`.
Do not edit by hand: change the generator and run it again.

## The starting point (2026 plan year, live)

- {len(live)} active TN-III Q1 plans ({sum(p.benefit_type == 'MED' for p in live)} medical, {sum(p.benefit_type == 'DEN' for p in live)} dental,
  {sum(p.benefit_type == 'VIS' for p in live)} vision, {sum(p.benefit_type in ('LIFE', 'STD', 'LTD') for p in live)} life and disability),
  with situs in {len({p.situs for p in live})} states, plus {sum(p.end != OPEN_END for p in plans)} plans that ended on 31 Dec 2025.
- 15 offering carriers mapped to {len({c.bpl for c in CARRIERS})} BPL carriers. Kaiser Permanente has three (California, Colorado,
  Mid-Atlantic), UnitedHealthcare three (New York, New Jersey, Texas) and Aetna two (Texas, Illinois). Only the Kaiser carriers
  and UnitedHealthcare New York and New Jersey have ZIP availability.
- Cohort Q1 with plan years 2025 and 2026, one rule set, {len(bases)} base plans, {len(BUNDLES)} bundles with
  {sum(len(m) for m in members.values())} bundle plans in effect, NAICS defaults, disability and life options and supplements.
- No renewal windows and no setups.

## What the 2027 BPL response contains

{len(bpl)} plans ({count_change:+.1f}% against the {len(live)} active plans; the warning threshold is 10%, so BPL-08 stays quiet).

| Scenario | Plans | Examples | What you should see |
|---|---|---|---|
{table}

Expected load summary: NEW {len(new)}, CONTINUING {continuing}, CONTINUING_RENAMED {len(s.renamed)}, GOING_AWAY {len(s.going_away)};
new benefit types [{NEW_BENEFIT_TYPE[0]}]; unmapped BPL carriers [Oscar Health]; {len(unresolved)} unresolved plans
({len(unresolved) - len(s.new['brand_new'])} of them before Oscar Health has an offering carrier: {', '.join(c for c in unresolved if not c.startswith('OS-'))}).
Carrier suggestions: {', '.join(f'{k} {len(v)}' for k, v in sorted(by_source.items()))}.

Carrier changes: {carrier_moves}.
Category changes: {', '.join(f'{c} ({s.attribute[c][1]} to {s.attribute[c][2]})' for c in attr('category'))}.
Situs changes: {', '.join(f'{c} ({s.attribute[c][1]} to {s.attribute[c][2]})' for c in attr('situs'))}.

## Step by step

**First steps.** Sign in as an Admin and open a renewal window for TN-III, OE quarter Q1, plan year 2027: open date today,
close date no more than three months later. As an Admin or CDM user, create the setup for TN-III Q1 2027 with the plan-year
start date 1 Jan 2027. Locally the load starts within about 15 seconds.

**Phase 01 - Pull and load.** The setup moves to Mapping, Phase 02. Check the load summary against the counts above.
The intake checks report BPL-05 ({len(s.attribute)} warnings, one per category or situs change) and nothing blocking.

**Phase 02 - Benefit types and carriers.** "Mark phase complete" fails first on FND-02: BPL carrier Oscar Health has no offering carrier.
Fix: in Benefit types and carriers > Carriers create an offering carrier (for example "Oscar Health") for BPL carrier Oscar Health. Its
{len(s.new['brand_new'])} plans then get it as a suggestion (SINGLE_MAPPING). Benefit type {NEW_BENEFIT_TYPE[0]} shows as new: either keep it,
or map it to VIS and its {len(s.new['benefit_type'])} plans use VIS. Optionally create "Kaiser Georgia" for Kaiser Permanente
(the two Kaiser plans in Georgia have no carrier in that state). Complete the phase.

**Phase 03 - Plan mapping.** Blocking first: PLN-01 and BAS-01 for the plans still without a carrier
({len(unresolved) - len(s.new['brand_new'])} after Phase 02), and PLN-05 for the {len(s.going_away)} undecided going-away proposals.
Fix: assign a carrier to each unresolved plan (only carriers of the plan's BPL carrier are offered: UnitedHealthcare Texas
for the UHC plans in Texas, Aetna Texas or Aetna Illinois for the Aetna plans, a Kaiser carrier for Georgia); then confirm the
going-away proposals (or keep some, with a reason). Review the {len(s.renamed)} renamed plans and the new plans' base plans.
FND-07 may warn if you give a Kaiser or UnitedHealthcare New York/New Jersey carrier to a plan outside its ZIP availability.

**Phase 04 - Plan-year setup.** Configuration continues from 2026; nothing is copied. Blocking first:
- COH-02: cohort Q1 has no plan year from 1 Jan 2027. Fix: add the cohort plan year 1 Jan 2027 to 31 Dec 2027.
- BUN-06: {len(bun06)} bundle plans point only to plans you confirmed as going away. Fix: end each of them (or keep the plan).

| Bundle | Base plan | Its only plan (going away) |
|---|---|---|
{bun06_lines}

Then add bundle plans for the new base plans you want to offer (FR-18: new plans are offered only through bundle plans).

**Phase 05 - Review and approve.** Full validation shows warnings only: BPL-05 ({len(s.attribute)}) and BUN-08 for every new plan whose
base plan is in no bundle ({len(no_bundle)} if you added none). PLN-06 stays quiet ({len(s.going_away)} of {len(live)} plans,
{len(s.going_away) * 100 / len(live):.1f}%, below 10%). A CDM or Business user who did not create the setup approves it.

**Phase 06 - Activate.** All {len(new)} new plans become active together, the confirmed going-away plans end on
31 Dec 2026 and the renamed plans take their new names. Reconciliation runs and the setup becomes Completed.

## Known gap: carrier change on a continuing plan (BR-15)

BR-15 says a carrier change ends the plan's current row on 31 Dec 2026 and adds a new row from 1 Jan 2027. The current load
compares only benefit type, situs and category (TDD 8.1.3, OI-19): the {len(s.carrier_change)} plans whose BPL carrier changed load as
CONTINUING with no warning and keep their 2026 offering carrier.
"""
    SHEET.write_text(text, encoding="utf-8", newline="\n")
    return {"new": len(new), "continuing": continuing, "renamed": len(s.renamed), "going_away": len(s.going_away),
            "unresolved": len(unresolved), "bun06": len(bun06), "bun08": len(no_bundle), "bpl": len(bpl), "live": len(live)}


# ---------------------------------------------------------------- checks and main

def check(plans, bpl):
    codes = [p.code for p in plans]
    assert len(codes) == len(set(codes)), "plan codes must be unique in the quarter"
    assert all(len(c) <= 24 for c in codes), "plan codes are at most 24 characters"
    known = set(codes)
    assert all(p.associated in known for p in plans if p.associated), "associated plans must exist"
    assert all(len(p.base_code) <= 32 for p in plans), "base plan codes are at most 32 characters"
    assert all(len(c.restriction or "") <= 16 for c in CARRIERS), "carrier rule restriction is at most 16 characters"
    ids = [x["planId"] for x in bpl]
    assert len(ids) == len(set(ids)), "BPL-02: plan IDs are unique"
    in_bpl = set(ids) | known
    assert all(x.get("associatedPlanId") in in_bpl for x in bpl if x.get("associatedPlanId")), "BPL-07"


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--seed", type=int, default=2027, help="random seed (same seed, same output)")
    seed = parser.parse_args().seed
    rng = random.Random(seed)
    codes = Codes()
    plans, mains = live_plans(rng, codes)
    bases = bases_of(plans)
    members = bundle_members(rng, bases)
    mark_bundle_exclusive(rng, members)
    scenario = choose_changes(rng, plans, mains, bases)
    new_plans(rng, codes, plans, scenario)
    counts = write_seed(plans, bases, members)
    bpl = write_bpl(plans, scenario)
    check(plans + [p for g in scenario.new.values() for p in g], bpl)
    summary = write_sheet(seed, plans, bases, members, scenario, bpl)
    for table, n in counts.items():
        print(f"{table:42s} {n:6d}")
    print(" ".join(f"{k}={v}" for k, v in summary.items()))


if __name__ == "__main__":
    main()
