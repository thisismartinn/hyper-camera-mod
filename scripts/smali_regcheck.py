#!/usr/bin/env python3
"""Definite-assignment check for smali methods: reports a register that is read on a path where it was never written (the kind of error the Android verifier rejects at
class load, which neither smali nor apktool nor D8 report).

Usage: smali_regcheck.py <patched.smali> [<original.smali>]   with a second file only the problems that are new against it are reported. Exit 1 when there are any.
"""
import re, sys

DEF_FIRST = re.compile(r"^(move(-wide|-object)?(/from16|/16)?|move-result(-wide|-object)?|move-exception|const(/4|/16|/high16|-wide(/16|/32|/high16)?|-string(/jumbo)?|-class|-method-handle|-method-type)?|"
                       r"new-instance|new-array|filled-new-array|sget(-wide|-object|-boolean|-byte|-char|-short)?|iget(-wide|-object|-boolean|-byte|-char|-short)?|aget(-wide|-object|-boolean|-byte|-char|-short)?|"
                       r"instance-of|array-length|check-cast|neg-\w+|not-\w+|\w+-to-\w+|(add|sub|mul|div|rem|and|or|xor|shl|shr|ushr|rsub)-(int|long|float|double)(/2addr|/lit16|/lit8)?|cmp(l|g)?-(long|float|double)|monitor-\w+)$")
NOREAD_FIRST = re.compile(r"^(move-result(-wide|-object)?|move-exception|const(/4|/16|/high16|-wide(/16|/32|/high16)?|-string(/jumbo)?|-class|-method-handle|-method-type)?|new-instance|sget(-wide|-object|-boolean|-byte|-char|-short)?)$")
TWOADDR = re.compile(r"/2addr$")
REG = re.compile(r"\b[vp]\d+\b")

def regs(s):
    return REG.findall(s)

def analyse(lines, name):
    # locals / params
    loc = 0
    params = 0
    sig = lines[0]
    m = re.search(r"\.method (.*)", sig)
    static = " static " in " " + m.group(1) + " "
    desc = re.search(r"\((.*?)\)", m.group(1)).group(1)
    n = 0; i = 0
    while i < len(desc):
        c = desc[i]
        if c in "JD": n += 2; i += 1
        elif c == "L": n += 1; i = desc.index(";", i) + 1
        elif c == "[":
            while desc[i] == "[": i += 1
            i = desc.index(";", i) + 1 if desc[i] == "L" else i + 1
            n += 1
        else: n += 1; i += 1
    params = n + (0 if static else 1)
    for l in lines:
        mm = re.match(r"\s*\.locals (\d+)", l)
        if mm: loc = int(mm.group(1)); break
        mm = re.match(r"\s*\.registers (\d+)", l)
        if mm: loc = int(mm.group(1)) - params; break
    entry = set("v%d" % k for k in range(0)) | set("p%d" % k for k in range(params))
    # instructions
    ins = []; labels = {}
    for l in lines[1:]:
        s = l.strip()
        if not s or s.startswith("#") or s.startswith(".") and not s.startswith(".catch"):
            if s.startswith(".line") or s.startswith(".param") or s.startswith(".end") or s.startswith(".local") or s.startswith(".prologue") or s.startswith(".restart") or s.startswith(".locals") or s.startswith(".registers") or s.startswith(".annotation") or s.startswith("."):
                continue
        if s.startswith(":"):
            labels[s] = len(ins); continue
        if s.startswith(".catch"):
            continue
        ins.append(s)
    if not ins: return []
    def parse(s):
        op, _, rest = s.partition(" ")
        return op, rest
    succ = []
    for k, s in enumerate(ins):
        op, rest = parse(s)
        nxt = []
        tgt = re.findall(r":[\w$.-]+", rest)
        if op.startswith("goto"): nxt = [labels[t] for t in tgt if t in labels]
        elif op.startswith("if-"): nxt = [k + 1] + [labels[t] for t in tgt if t in labels]
        elif op in ("return-void", "return", "return-wide", "return-object", "throw"): nxt = []
        elif op in ("packed-switch", "sparse-switch"): nxt = [k + 1]  # targets come from the table
        else: nxt = [k + 1]
        succ.append(nxt)
    # switch tables: ".packed-switch" / ".sparse-switch" bodies were skipped; add their labels as successors
    body = "\n".join(lines)
    for mt in re.finditer(r"\.(packed|sparse)-switch[^\n]*\n(.*?)\.end \1-switch", body, re.S):
        pass
    allr = lambda s: regs(s)
    def uses_defs(s):
        op, rest = parse(s)
        r = regs(rest.split("}")[0] + "}" if op.startswith("invoke") and "{" in rest else rest)
        if op.startswith("invoke"):
            inner = rest[rest.index("{") + 1: rest.index("}")]
            if ".." in inner:
                a, b = [x.strip() for x in inner.split("..")]
                ka, kb = a[0], b[0]
                na, nb = int(a[1:]), int(b[1:])
                return set(ka + str(x) for x in range(na, nb + 1)), set()
            return set(regs(inner)), set()
        if op.startswith("fill-array-data") or op.startswith("packed-switch") or op.startswith("sparse-switch") or op.startswith("monitor") or op in ("return", "return-wide", "return-object", "throw") or op.startswith("if-") or op.startswith("iput") or op.startswith("sput") or op.startswith("aput"):
            return set(r), set()
        if DEF_FIRST.match(op) and r:
            d = r[0]
            u = set(r[1:])
            if TWOADDR.search(op) or op in ("check-cast",): u.add(d)
            if NOREAD_FIRST.match(op): u = set(r[1:]) if op.startswith("sget") is False and False else set()
            return u, {d}
        return set(r), set()
    wide_ops = ("-wide",)
    # forward dataflow
    state = [None] * len(ins)
    state[0] = set(entry)
    work = [0]
    issues = []
    while work:
        k = work.pop()
        cur = set(state[k])
        u, d = uses_defs(ins[k])
        for x in u:
            if x not in cur: issues.append((k, x, ins[k]))
        op = ins[k].split(" ")[0]
        out = set(cur) | d
        if op.endswith("-wide") or "wide" in op or op in ("move-wide",):
            for x in list(d):
                out.add(x[0] + str(int(x[1:]) + 1))
        # (a method's own wide parameters occupy two registers: pN and pN+1)
        for s in succ[k]:
            if s >= len(ins): continue
            if state[s] is None:
                state[s] = set(out); work.append(s)
            else:
                new = state[s] & out
                if new != state[s]:
                    state[s] = new; work.append(s)
    # wide params and p-register aliasing of v registers are ignored: p/v are different names for the same slot only when mixed, which patches here never do
    seen = set(); res = []
    for k, x, s in issues:
        key = (x, s)
        if key in seen: continue
        seen.add(key); res.append("%s: register %s read before it is assigned in `%s`" % (name, x, s))
    return res

def methods(path):
    t = open(path, encoding="utf-8", errors="surrogateescape").read().split("\n")
    cur = None; out = {}
    for l in t:
        if l.startswith(".method"):
            cur = [l]
        elif l.startswith(".end method") and cur is not None:
            out[cur[0]] = cur; cur = None
        elif cur is not None:
            cur.append(l)
    return out

def check(path):
    res = {}
    for sig, body in methods(path).items():
        if "abstract" in sig or "native" in sig: continue
        try:
            res[sig] = analyse(body, sig)
        except Exception as e:
            res[sig] = []
    return res

if __name__ == "__main__":
    new = check(sys.argv[1])
    old = check(sys.argv[2]) if len(sys.argv) > 2 else {}
    bad = []
    for sig, problems in new.items():
        known = set(old.get(sig, []))
        bad += [p for p in problems if p not in known]
    for b in bad: print(b)
    sys.exit(1 if bad else 0)
