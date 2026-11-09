#!/usr/bin/env python3
"""Light-base patch 105: remove unused heavy assets & native libraries, stub their JNI loaders, and enable deflate compression.

1. Removes unused asset directories:
   - assets/vp (Vlog / Video Pro templates)
   - assets/live (Live video background music)
   - assets/cg (Cinemagraph / clone assets)
   - assets/mlkit_barcode_models (Google MLKit barcode models)
   - assets/video_watermarks (Video watermark assets)
2. Removes unused native libraries from lib/arm64-v8a:
   - libDocumentProcess.so, libmiocr_wrapper.so (Document scan & OCR)
   - libMiVideoSDK.so, libMiShortVideoSDK.so, libmiffmpeg.so, libijkffmpeg.so, libijkplayer.so, libijksdl.so (Vlog / Short video editors & player)
   - libbarhopper_v3.so (Google MLKit barcode scanner)
3. Stubs JNI loaders and model openers so no code path can throw UnsatisfiedLinkError or IllegalStateException.
4. Updates apktool.yml doNotCompress list so .dex and .so files are deflate-compressed while resources.arsc,
   dexopt profiles, and media files remain STORED and 4-byte aligned.

Usage: 105_trim_light_bloat.py <decoded-dir>
"""
import os, re, shutil, sys

root = sys.argv[1]

def find(rel):
    for d in sorted(os.listdir(root)):
        if d.startswith("smali") and os.path.exists(os.path.join(root, d, rel)):
            return os.path.join(root, d, rel)
    sys.exit("trim_light_bloat: %s not found" % rel)

def rw(path, fn):
    t = open(path, encoding="utf-8", errors="surrogateescape").read()
    t2 = fn(t)
    open(path, "w", encoding="utf-8", errors="surrogateescape").write(t2)

def replace_once(t, pat, repl, desc):
    h = list(pat.finditer(t))
    if len(h) != 1:
        sys.exit("trim_light_bloat: expected exactly 1 %s, found %d" % (desc, len(h)))
    m = h[0]
    return t[:m.start()] + (repl(m) if callable(repl) else repl) + t[m.end():]

# 1. Remove unused asset directories
asset_dirs = [
    "assets/vp",
    "assets/live",
    "assets/cg",
    "assets/mlkit_barcode_models",
    "assets/video_watermarks",
]
removed_assets = 0
for rel_dir in asset_dirs:
    full = os.path.join(root, rel_dir)
    if os.path.isdir(full):
        shutil.rmtree(full)
        removed_assets += 1
    else:
        sys.exit("trim_light_bloat: expected asset directory %s not found" % rel_dir)
print("trim_light_bloat: removed %d asset directories (%s)" % (removed_assets, ", ".join(asset_dirs)))

# 2. Remove unused native libraries
native_libs = [
    "libDocumentProcess.so",
    "libmiocr_wrapper.so",
    "libMiVideoSDK.so",
    "libMiShortVideoSDK.so",
    "libmiffmpeg.so",
    "libijkffmpeg.so",
    "libijkplayer.so",
    "libijksdl.so",
    "libbarhopper_v3.so",
]
lib_dir = os.path.join(root, "lib", "arm64-v8a")
for so_name in native_libs:
    full = os.path.join(lib_dir, so_name)
    if os.path.isfile(full):
        os.remove(full)
    else:
        sys.exit("trim_light_bloat: expected native lib %s not found" % so_name)
print("trim_light_bloat: removed %d native libraries from lib/arm64-v8a" % len(native_libs))

# 3. Stub JNI loaders and asset openers for removed libraries/models

# 3a. DocumentProcessJNI.<clinit>
rw(
    find("com/xiaomi/ocr/sdk/imgprocess/DocumentProcessJNI.smali"),
    lambda t: replace_once(
        t,
        re.compile(r"(\.method static constructor <clinit>\(\)V\n)[\s\S]*?(\.end method)"),
        lambda m: m.group(1) + "    .locals 0\n\n    return-void\n" + m.group(2),
        "DocumentProcessJNI.<clinit>"
    )
)

# 3b. ku/a.smali: stub DocumentProcessJNI.nativeInit and nativeRelease calls
def patch_ku_a(t):
    pat_init = re.compile(
        r"    invoke-static \{p1, v3\}, Lcom/xiaomi/ocr/sdk/imgprocess/DocumentProcessJNI;->nativeInit\(Ljava/lang/String;Ljava/lang/String;\)J\n\n"
        r"    move-result-wide v3\n"
    )
    t = replace_once(t, pat_init, "    const-wide/16 v3, 0x0\n", "ku/a.<init> nativeInit")
    pat_rel = re.compile(
        r"    invoke-static \{v3, v4\}, Lcom/xiaomi/ocr/sdk/imgprocess/DocumentProcessJNI;->nativeRelease\(J\)V\n\n"
    )
    t = replace_once(t, pat_rel, "", "ku/a.a() nativeRelease")
    return t
rw(find("ku/a.smali"), patch_ku_a)

# 3c. OCREngine.<clinit>: keep INSTANCE with sIsLoadSuccess = false, drop loadLibrary("miocr_wrapper")
rw(
    find("com/xiaomi/ocr/sdk_ocr/OCREngine.smali"),
    lambda t: replace_once(
        t,
        re.compile(r"(\.method static constructor <clinit>\(\)V\n)[\s\S]*?(\.end method)"),
        lambda m: (
            m.group(1)
            + "    .locals 1\n\n"
            + "    new-instance v0, Lcom/xiaomi/ocr/sdk_ocr/OCREngine;\n\n"
            + "    invoke-direct {v0}, Lcom/xiaomi/ocr/sdk_ocr/OCREngine;-><init>()V\n\n"
            + "    sput-object v0, Lcom/xiaomi/ocr/sdk_ocr/OCREngine;->INSTANCE:Lcom/xiaomi/ocr/sdk_ocr/OCREngine;\n\n"
            + "    const/4 v0, 0x0\n\n"
            + "    sput-boolean v0, Lcom/xiaomi/ocr/sdk_ocr/OCREngine;->sIsLoadSuccess:Z\n\n"
            + "    return-void\n"
            + m.group(2)
        ),
        "OCREngine.<clinit>"
    )
)

# 3d. BarhopperV3.<init> & Ce/a.smali
rw(
    find("com/google/android/libraries/barhopper/BarhopperV3.smali"),
    lambda t: replace_once(
        t,
        re.compile(
            r"    const-string p0, \"barhopper_v3\"\n\n"
            r"    invoke-static \{p0\}, Ljava/lang/System;->loadLibrary\(Ljava/lang/String;\)V\n\n"
        ),
        "",
        "BarhopperV3.<init> loadLibrary"
    )
)

def patch_ce_a(t):
    # c(...)Ljava/util/ArrayList; -> return new ArrayList()
    pat_c = re.compile(
        r"(\.method public final c\(Lcom/google/android/gms/dynamic/IObjectWrapper;Lcom/google/android/gms/internal/mlkit_vision_barcode_bundled/zzcc;Lcom/google/android/libraries/barhopper/RecognitionOptions;\)Ljava/util/ArrayList;\n)"
        r"[\s\S]*?"
        r"(\.end method)"
    )
    t = replace_once(
        t, pat_c,
        lambda m: (
            m.group(1)
            + "    .locals 0\n\n"
            + "    new-instance p0, Ljava/util/ArrayList;\n\n"
            + "    invoke-direct {p0}, Ljava/util/ArrayList;-><init>()V\n\n"
            + "    return-object p0\n"
            + m.group(2)
        ),
        "Ce/a.c()"
    )
    for mname in ("zzd", "zzf"):
        pat_m = re.compile(
            r"(\.method public final " + mname + r"\(\)V\n)[\s\S]*?(\.end method)"
        )
        t = replace_once(
            t, pat_m,
            lambda m: m.group(1) + "    .locals 0\n\n    return-void\n" + m.group(2),
            "Ce/a." + mname + "()"
        )
    return t
rw(find("Ce/a.smali"), patch_ce_a)

# 3e. videosdk/XmsContext & shortvideo/XmsContext
for rel_xms, lib_name in (
    ("com/xiaomi/milab/videosdk/XmsContext.smali", "MiVideoSDK"),
    ("com/xiaomi/milab/shortvideo/XmsContext.smali", "MiShortVideoSDK"),
):
    rw(
        find(rel_xms),
        lambda t, ln=lib_name: replace_once(
            t,
            re.compile(
                r"    const-string v0, \"" + ln + r"\"\n\n"
                r"    invoke-static \{v0\}, Ljava/lang/System;->loadLibrary\(Ljava/lang/String;\)V\n\n"
            ),
            "",
            rel_xms + " loadLibrary"
        )
    )

# 3f. IjkMediaPlayer.loadLibrariesOnce
rw(
    find("tv/danmaku/ijk/media/player/IjkMediaPlayer.smali"),
    lambda t: replace_once(
        t,
        re.compile(
            r"(\.method public static loadLibrariesOnce\(Ltv/danmaku/ijk/media/player/IjkLibLoader;\)V\n)"
            r"[\s\S]*?"
            r"(\.end method)"
        ),
        lambda m: m.group(1) + "    .locals 0\n\n    return-void\n" + m.group(2),
        "IjkMediaPlayer.loadLibrariesOnce"
    )
)

# 3g. r6/f1.prepare, MiLiveModule.loadLibs, MiLiveMasterModule.loadLibs
rw(
    find("r6/f1.smali"),
    lambda t: replace_once(
        t,
        re.compile(r"(\.method public final prepare\(\)V\n)[\s\S]*?(\.end method)"),
        lambda m: m.group(1) + "    .locals 0\n\n    return-void\n" + m.group(2),
        "r6/f1.prepare"
    )
)

for rel_live in (
    "com/xiaomi/microfilm/milive/mode/MiLiveModule.smali",
    "com/xiaomi/milive/mode/MiLiveMasterModule.smali",
):
    rw(
        find(rel_live),
        lambda t, rl=rel_live: replace_once(
            t,
            re.compile(
                r"(\.method public static declared-synchronized loadLibs\(Landroid/content/Context;I\)V\n)"
                r"[\s\S]*?"
                r"(\.end method)"
            ),
            lambda m: m.group(1) + "    .locals 0\n\n    return-void\n" + m.group(2),
            rl + " loadLibs"
        )
    )

print("trim_light_bloat: stubbed JNI loaders in 11 classes")

# 4. Enable deflate compression for .dex and .so in apktool.yml
yml_path = os.path.join(root, "apktool.yml")
def patch_yml(t):
    drop_prefixes = (
        "- classes.dex",
        "- lib/",
        "- assets/cg/",
        "- assets/vp/",
        "- assets/live/",
        "- assets/leica-v4/dsp/",
        "- assets/mlkit_barcode_models/",
        "- assets/video_watermarks/",
    )
    out = []
    dropped = 0
    for line in t.splitlines(True):
        s = line.strip()
        if any(s.startswith(p) for p in drop_prefixes):
            dropped += 1
            continue
        out.append(line)
    if dropped < 50:
        sys.exit("trim_light_bloat: expected at least 50 doNotCompress entries to drop in apktool.yml, dropped %d" % dropped)
    print("trim_light_bloat: removed %d doNotCompress entries in apktool.yml (deflate enabled for .dex and .so)" % dropped)
    return "".join(out)
rw(yml_path, patch_yml)
