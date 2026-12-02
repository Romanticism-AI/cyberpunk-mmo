"""NEON DISTRICT: standalone proposal simulator, NOT connected to live mod.
Run: python tools/balance_v1.py (Python 3.11+, no dependencies).
"""
from dataclasses import dataclass, field

RENT, ENTRY, BACKPACK = 420, 180, 140
DAY = 86_400
PERIOD, GRACE = 15 * DAY, 3 * DAY
CAP, ALPHA_CAP = 30, 15
PRO_THRESHOLDS = (0, 100, 320, 750, 1450)


def next_xp(level):
    if not 1 <= level < CAP:
        raise ValueError('level outside curve')
    n = level - 1
    return 60 + 25*n + 5*n*n


def threshold(level):
    if not 1 <= level <= CAP:
        raise ValueError('level outside curve')
    return sum(next_xp(i) for i in range(1, level))


def level_of(xp, cap=ALPHA_CAP):
    return max(i for i in range(1, cap+1) if threshold(i) <= max(0, xp))


def band(level):
    return 1 if level <= 5 else 2 if level <= 9 else 3


def adjusted_xp(base, actor_band, activity_tier, repetition=0):
    gap = max(0, actor_band - activity_tier)
    difficulty = (100, 40, 10)[min(2, gap)]
    repeat = 100 if repetition < 10 else 50 if repetition < 20 else 10
    return base*difficulty*repeat//10000


@dataclass(frozen=True)
class Job:
    name: str
    issuer: str
    tier: int
    wage: int
    materials: int
    xp: int
    profession: str
    skill_xp: int
    minutes: int

    def payout(self, priority=False):
        return self.materials + self.wage*(125 if priority else 100)//100


JOBS = (
    Job('transport_local','Mara',1,40,0,60,'logistics',18,10),
    Job('market_cleanup','Nela',1,35,0,50,'recovery',15,10),
    Job('supply_t1','Mara',1,45,58,70,'logistics',20,15),
    Job('hunt_u01','Ivo',1,40,8,60,'none',0,15),
    Job('kitchen_t1','Ivo',1,40,0,55,'cook',18,12),
    Job('mechanic_t1','Taro',1,45,0,65,'mechanic',20,12),
    Job('transport_sensitive','Mara',2,80,0,115,'logistics',30,18),
    Job('incident_cleanup','Mara',2,75,0,110,'recovery',28,15),
    Job('street_intervention','Mara',2,110,0,140,'none',0,20),
    Job('mechanic_t2','Taro',2,85,0,125,'mechanic',35,18),
    Job('chemical_t2','Sable',2,80,0,115,'chemist',32,18),
    Job('clinical_t2','Clinic',2,85,0,120,'ripperdoc',32,20),
    Job('community_emergency','Mara',2,70,24,105,'logistics',25,15),
    Job('s03_recovery','Mara',3,140,0,200,'recovery',50,25),
    Job('q03_samples','Mara',3,150,0,220,'recovery',50,30),
    Job('militech_security','Militech',3,155,0,220,'none',0,25),
    Job('specialist_commission','Taro',3,130,0,180,'mechanic',48,25),
)


@dataclass
class Quota:
    day: int = -1
    used: int = 0
    priority_used: bool = False
    active: tuple | None = None
    seen: set = field(default_factory=set)
    settled: set = field(default_factory=set)

    def roll(self, now):
        if now < self.day:
            raise ValueError('clock moved backwards')
        if now > self.day:
            self.day, self.used, self.priority_used = now, 0, False
            self.seen.clear()
            if self.active:
                self.seen.add(self.active[1])

    def accept(self, now, event, family, priority=False):
        self.roll(now)
        if self.active or self.used >= 3 or event in self.settled or family in self.seen or priority and self.priority_used:
            return False
        self.active = (event, family, priority)
        self.seen.add(family)
        if priority:
            self.priority_used = True
        return True

    def finish(self, now, event, paid_or_completed):
        self.roll(now)
        if not self.active or self.active[0] != event or event in self.settled:
            return False
        if paid_or_completed:
            self.used += 1
            self.settled.add(event)
            if self.active[2]:
                self.priority_used = True
        self.active = None
        return True


def reentry_cost(arrears):
    if not 0 <= arrears <= RENT:
        raise ValueError('invalid debt')
    return ENTRY + RENT + arrears


def evict(now, due):
    return due is not None and now >= due + GRACE


# wages exclude reimbursement; net resource sales exclude goods used in a gig.
SESSIONS = (
    ('casual', 30, 50, 10, 14, 6, 6),
    ('regular', 60, 115, 20, 26, 12, 8),
    ('advanced', 75, 220, 35, 28, 50, 8),
)


def session_net(row):
    _, _, wages, trade, food, wear, _ = row
    return wages + trade - food - wear


def progression_example():
    xp, mara, history = 0, 0, []
    # Three distinct eligible jobs per session, two from Mara; fixed illustrative XP values.
    for day in range(1, 31):
        start_level = level_of(xp)
        tier = band(start_level)
        xp += (195 if tier == 1 else 375 if tier == 2 else 600) + (45 if tier == 1 else 60 if tier == 2 else 90)
        if day == 1:
            xp += 90  # one-time tutorial, not a repeatable job
        mara += 2
        history.append((day, xp, level_of(xp), mara))
        if level_of(xp) >= 10 and mara >= 12:
            return history
    raise AssertionError('simulation did not reach frontier')


def test():
    assert threshold(6) == 700 and threshold(10) == 2460 and threshold(15) == 7210
    assert all(next_xp(i) < next_xp(i+1) for i in range(1, CAP-1))
    assert all(level_of(threshold(i)) == i for i in range(1, ALPHA_CAP+1))
    assert adjusted_xp(100,3,1) == 10 and adjusted_xp(100,3,3,20) == 10
    assert ENTRY > BACKPACK and reentry_cost(0) == 600 and reentry_cost(RENT) == 1020
    assert not evict(100+GRACE-1,100) and evict(100+GRACE,100)
    q = Quota()
    assert q.accept(0,'a','supply') and q.finish(0,'a',True)
    assert not q.accept(0,'a','supply') and not q.accept(0,'b','supply')
    assert q.accept(0,'b','transport',True) and q.finish(0,'b',False)
    assert not q.accept(0,'c','incident',True)
    assert q.accept(0,'c','incident') and q.finish(0,'c',True)
    assert q.accept(0,'d','hunt') and q.finish(0,'d',True)
    assert not q.accept(0,'e','mechanic')
    assert q.accept(1,'e','mechanic') and q.finish(2,'e',True)
    assert q.used == 1 and not q.finish(2,'e',True)
    assert q.accept(2,'f','supply') and q.finish(2,'f',True)
    assert q.accept(2,'g','transport') and q.finish(2,'g',True)
    assert not q.accept(2,'h','hunt')
    assert JOBS[2].payout() == 103 and JOBS[2].payout(True) == 114
    assert [session_net(row) for row in SESSIONS] == [40,97,177]
    assert progression_example()[-1] == (7,2550,10,14)


if __name__ == '__main__':
    test()
    print('PASS: curve, XP reduction, quota, lease, payout, scenarios')
    print('level thresholds:', [(i, threshold(i)) for i in (1,2,3,4,5,6,7,8,9,10,12,15,20,30)])
    print('frontier scenario:', progression_example())
    for row in SESSIONS:
        net = session_net(row)
        print(row[0], 'net/session', net, '15-day net after rent', net*row[-1]-RENT)
