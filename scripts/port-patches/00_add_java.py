#!/usr/bin/env python3
"""Port patch 00: add the smali of the compiled java/ sources as a new smali_classesN folder.

Usage: 00_add_java.py <decoded-dir> <compiled-smali-dir>
"""
import os, re, shutil, sys

root, src = sys.argv[1:3]
nums = [int(m.group(1)) for d in os.listdir(root) if (m := re.fullmatch(r"smali_classes(\d+)", d))]
dest = os.path.join(root, "smali_classes%d" % (max(nums + [1]) + 1))
shutil.copytree(src, dest)
print("add_java: %s -> %s" % (src, os.path.basename(dest)))
