#!/usr/bin/env python3
"""Light-base patch 101: declares essentialmoments.probe.HalTestActivity (a hand-started HAL test, see its source) in the manifest.

Start it with: adb shell am start -n <package>/essentialmoments.probe.HalTestActivity
It is not a launcher activity, so nothing changes in normal use.

Usage: 101_haltest_light.py <decoded-dir>   Fails unless </application> occurs exactly once.
"""
import os, sys

root = sys.argv[1]
p = os.path.join(root, "AndroidManifest.xml")
t = open(p, encoding="utf-8").read()
if t.count("</application>") != 1 or "HalTestActivity" in t:
    sys.exit("haltest: expected exactly one </application> and no existing HalTestActivity")
act = '<activity android:name="essentialmoments.probe.HalTestActivity" android:exported="true" android:theme="@android:style/Theme.DeviceDefault.NoActionBar" android:screenOrientation="portrait"/>'
open(p, "w", encoding="utf-8").write(t.replace("</application>", act + "</application>"))
print("haltest: HalTestActivity declared")
