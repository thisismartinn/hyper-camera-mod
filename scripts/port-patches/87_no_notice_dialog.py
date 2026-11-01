#!/usr/bin/env python3
"""Port patch 87: hide the port's start-up "Software notice" dialog (title 软件说明) at runtime.

Patch 80 looks for the dialog's text in the smali and finds nothing in this port (the text is not stored as a plain or XOR-decoded literal), so the dialog is caught when it is shown: after every
`Dialog.show()` call (invoke-virtual or invoke-super on android.app.Dialog) `essentialmoments.stock.NoticeGuard.afterShow(dialog)` is called. It looks for the notice's phrases in the window and, only if
found, makes it invisible and dismisses it. Dialogs of the app's own classes (essentialmoments/) are not touched.

Usage: 87_no_notice_dialog.py <decoded-dir>   Fails when fewer than 3 show() calls are found.
"""
import os, re, sys

root = sys.argv[1]
pat = re.compile(r"(?P<line>^[ \t]*invoke-(?:virtual|super) \{(?P<reg>[vp]\d+)\}, Landroid/app/Dialog;->show\(\)V\n)", re.M)
count = 0
for d in sorted(os.listdir(root)):
    if not d.startswith("smali"):
        continue
    for base, _, files in os.walk(os.path.join(root, d)):
        if "/essentialmoments" in base.replace(os.sep, "/") + "/":
            continue
        for f in files:
            if not f.endswith(".smali"):
                continue
            p = os.path.join(base, f)
            t = open(p, encoding="utf-8", errors="surrogateescape").read()
            if "Landroid/app/Dialog;->show()V" not in t:
                continue
            n = len(pat.findall(t))
            if not n:
                continue
            t = pat.sub(lambda m: m.group("line") + "    invoke-static {%s}, Lessentialmoments/stock/NoticeGuard;->afterShow(Landroid/app/Dialog;)V\n" % m.group("reg"), t)
            open(p, "w", encoding="utf-8", errors="surrogateescape").write(t)
            count += n
if count < 3:
    sys.exit("no_notice_dialog: only %d Dialog.show() calls found" % count)
print("no_notice_dialog: NoticeGuard.afterShow added after %d Dialog.show() calls" % count)
