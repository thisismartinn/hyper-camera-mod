#!/usr/bin/env python3
"""Port patch 60: restore the stock Legend style carousel in the style selector fragment.

The port's fragment (`FragmentLegendarySelected`, has the field `v43Dialog`) replaced the stock `initView` (which builds the style carousel) with a few lines that hide
the view and open the port's own dialog (`LeicaV43Ui`). The adapter, the item decoration and the item click path of the stock carousel are still in the port (the 18 Pro
build's `c6.*` classes with every name shifted by one letter), so this patch swaps `initView` for the stock one, translated:

  c6.c -> c6.d (fragment), c6.f -> c6.g (adapter), c6.d -> c6.e (item decoration), C3.a -> E1.C1 (adapter listener), r2.B -> r2.C (legend component),
  r2.n1 -> r2.o1, X.i -> M9.C (case 2: RecyclerView.setAdapter), Gs.k case 6 -> X.h case 2 (enter animation), fragments.d -> fragments.e.
Resource ids are resolved by name from the decoded `res/values/public.xml`. The title comes from the legend component, the "powered by" sub title is left empty, the accessibility
announcement of the stock code is dropped.

Usage: 60_stock_carousel.py <decoded-dir>   Fails unless the fragment and every resource name are found.
"""
import os, re, sys

root = sys.argv[1]
here = os.path.dirname(os.path.abspath(__file__))
tpl = open(os.path.join(here, "stock_carousel_initview.smali.tpl"), encoding="utf-8").read()

pub = open(os.path.join(root, "res", "values", "public.xml"), encoding="utf-8").read()
ids = {}
for name in sorted(set(re.findall(r"@@(\w+)@@", tpl))):
    m = re.search(r'<public type="id" name="%s" id="(0x[0-9a-f]+)"' % re.escape(name), pub)
    if not m:
        sys.exit("stock_carousel: resource id %s not found in public.xml" % name)
    ids[name] = m.group(1)
for name, v in ids.items():
    tpl = tpl.replace("@@%s@@" % name, v)

hits = []
for d in sorted(os.listdir(root)):
    if not d.startswith("smali"):
        continue
    for dp, _, fs in os.walk(os.path.join(root, d)):
        for f in fs:
            if f.endswith(".smali"):
                p = os.path.join(dp, f)
                t = open(p, encoding="utf-8", errors="surrogateescape").read()
                if "FragmentLegendarySelected" in t and ".field public v43Dialog:" in t:
                    hits.append((p, t))
if len(hits) != 1:
    sys.exit("stock_carousel: expected exactly 1 fragment, found %d" % len(hits))
p, t = hits[0]
pat = re.compile(r"\.method public final initView\(Landroid/view/View;\)V\n.*?\.end method", re.S)
if len(pat.findall(t)) != 1:
    sys.exit("stock_carousel: expected exactly 1 initView")
new = t[:0] + pat.sub(lambda m: tpl.rstrip("\n"), t, count=1)
open(p, "w", encoding="utf-8", errors="surrogateescape").write(new)
print("stock_carousel: initView replaced in %s (ids %s)" % (os.path.relpath(p, root), ", ".join("%s=%s" % kv for kv in sorted(ids.items()))))
