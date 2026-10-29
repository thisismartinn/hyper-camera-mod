# M10R port analysis

Static analysis (jadx 1.5.1 decompile + file listing) of the ~500 MB repackaged Xiaomi Camera port
that enables Leica Essential M10R on the 17 Ultra. Nothing was run or debugged on a device.
This repo contains notes only; no Xiaomi models, libraries or APK files.

## Key finding: M10R is JPEG in, JPEG out

The port's own code lives in `com.codex.*` and `com.leicamoments.app` (not the stock camera code).
`LeicaEngine.processM10R(jpeg)` runs three stages on an already-saved JPEG:

1. `MadridLegendary.process(jpeg, "M10R")`: native `filter()` in `libzxdridlegend.so`, a LUT/tone pass driven by
   `lm_leica_filter_param_m10r_snapshot.bin` (1.6 MB).
2. `LegendaryPostProcessor.processM10R(...)`:
   - `applyStyle(...)` (native, `libzxicamodelembed.so` -> `libzxyletrans_runner.so`) runs the `styletrans_low/high/colorfix`
     models on the Hexagon DSP through QNN. Fixed args `lux=200`, `cct=5500`; image is rotated to landscape first.
   - `applyWarmOriginalFilter(bmp, m10rBin, 200, 5500, 1.0, time, 0.6, -0.95, 0.3)` is a native filter pass using the M10R bin.
3. `MadridShader.applyToJpeg(jpeg, 0.3)`: pure-Java vignette (no native or model dependency).

`copyExif` re-attaches the source EXIF. Fallbacks exist (LUT only, CPU patch chain), so a failed model load gives a
degraded look rather than a crash.

M10R shares the same styletrans models as M9/M9+; the M10R-specific data is the 1.6 MB filter-param bin and the constants above.

## Consequences

- **Companion processor is realistic.** The input is an ordinary sRGB JPEG, so a small app can take the stock camera's
  saved photo and run the same chain. It needs no RAW, depth or per-frame data.
- **Unknown:** the code that writes the `legendmode` tag lives elsewhere and is not traced yet.
- **Unknown:** whether the stock 17 Ultra photo has the same tone as the port's capture path. The port may feed
  tuned captures (`M9CaptureTuning`, `LowLightCapture`), which would change the look.
- **Models are DSP-targeted** (`V81` Hexagon skel + stub, `"runtime": "dsp"`). Running on a different SoC needs a
  different skel; the CPU fallback is the degraded path.

## Minimal keep-list (to be validated by testing)

Native libs (`lib/arm64-v8a/`, ~38 MB): `libzxicamodelembed`, `libzxdridlegend`, `libzxyletrans_runner`, `libzxalgo_styletrans`,
`libzxSceneSeg`, `libzxalgo_utils`, `libzx+_shared`, `libzxbase`, `libzxnHtp`, `libzxnHtpV81Stub`, `libzxnSystem`, `libzxnCpu`.
Dependencies confirmed with `readelf -d` plus the dlopen strings in `libzxicamodelembed`/`libzxyletrans_runner`.

Assets (~55 MB): `lm_leica-v4/{styletrans_params.json, styletrans_low.minn, styletrans_high.minn, styletrans_colorfix.minn}`,
`lm_leica-v4/dsp/libQnnHtpV81{,Skel}.so`, `lm_leica_filter_param_m10r_snapshot.bin`.

Estimated total: ~93 MB native + assets, versus ~500 MB for the full port. The 15 dex files are not trimmed; the
Java side is about 5 small classes (`LeicaEngine` M10R path, `LegendaryPostProcessor`, `MadridLegendary`, `MadridShader`,
`DenoiseFlow`).

Not needed for M10R: `fullm9` (ONNX), `monopan`, `legend85-experiment`, `human_segmentation_768`, `lm_seplut_fivek.onnx`, `lm_lut_alexa.bin`,
adaptive-LUT files, `libmadridlegend` and all stock-camera UI/resources.

## Open items

- Confirm the JNI names/signatures in `libzxicamodelembed`/`libzxdridlegend` (they are loaded via `System.load` from
  `nativeLibraryDir`, so the companion must use the same package-bound JNI class names).
  The native methods are bound to `com.codex.lmoments.LegendaryPostProcessor` and `MadridLegendary`; copying those classes
  verbatim is the simplest route.
- Trace where `legendmode` is written.
- Test on the 17 Ultra: stock-camera JPEG -> companion -> compare against the port's output.
- Do not commit or release Xiaomi's files. Any build that bundles them stays private.

## legend85-experiment (not part of M10R)

`LegendExperimentActivity` ("Legend Moment - factory model experiment") is a diagnostic screen. It copies Xiaomi's original
M9 model compiled for Hexagon V85 (`m9-v81.minn`, 40 MB) plus the QNN libs, and runs `liblegend85_probe.so` as a subprocess to call
`getBinaryInfo` / `backendCreate` / `deviceCreate` / `contextCreateFromBinary`. Its own status text says the V85 -> V81 graph
still fails to load on the DSP and can't be used for shooting. It is a dead-end experiment; safe to drop (~60 MB).

## legendmode writer

`com.codex.lmoments.LeicaMark.mark(jpeg)` is pure Java with no native or model dependency. It rewrites the JPEG's metadata:
strips composite/extra EXIF, writes an EXIF block with Make, Model, theme `"Madrid"` (tag 34973), `legendmode=1` (tag 34992 / 0x88B0),
mode `"256"` (tag 42593), plus `XIAOMI_CUSTOMIZE` and Xiaomi aux/comment JSON blobs (device strings such as `xuanyuan`).
It can be copied into a companion app as is.

## 18 Pro reference APK (`Mi18Pro_6.8.002090.2.apk`, 199 MB)

Stock camera UI with about 4.9 MB of watermark assets and 48 MB of libs. It has no legend models.
Both APKs contain `com.xiaomi.legendMode.capsInfo`, so the port is probably a modified 18 Pro-era camera with the `com.codex.*` code added.

## Port vs 18 Pro reference diff (static)

- All 49 native libs in the 18 Pro APK exist in the port with identical sizes; every 18 Pro asset also exists in the port.
- Stock feature code is present in both with near-identical footprint: `features/mode/legendary/{LegendaryModule,LegendaryEnter}`,
  `DepthFieldView`, `DepthExpandSettingFragment`, CMOS and 35/75mm references (counts within +/-2 files).
  The `LegendaryModule` diff is only obfuscation renames. Obfuscated names differ per build, so class-name diffs are noisy.
- The port's behavioural changes are the `com.codex.*` / `com.leicamoments.*` code (~100 classes) called from about 40 stock
  files (~60 call sites: `Camera`, `l9/*` capture steps, `Kr/i`, `j9/C4634D`, `r2/B0`, `i9/f`, ...).
- Main hook classes: `MomentCaptureChain` (capture -> post chain), `PreviewTone`, `AdaptiveLens`, `OemExtensionSession`,
  `SoftwareRaw` (forced/tele sensor lists), `CameraZoomCalibration`, `LeicaV43Ui`, `MomentBridge` (style list ORIGINAL/M3/M9/M9P/M10R/M4/M13/ADAPTIVE).
- Open: which of those hooks are needed for 35/75mm legendary and depth UI to work on the 17 Ultra, versus what the 18 Pro build does by itself.

## Revised keep-list for M10R + M3 (supersedes the earlier estimate)

Checked with `readelf -d`, dlopen strings and the decompiled loaders. Not yet tested on a device.

**Native libs (`lib/arm64-v8a/`), 14 files, 56.5 MB** (closure from `libzxicamodelembed`, `libzxdridlegend`, `libzxyletrans_runner`, `libzxnopan_runner`):
`libzx+_shared`, `libzxbase`, `libzxalgo_utils`, `libzxalgo_styletrans` (13.7 MB), `libzxSceneSeg` (8.2 MB), `libzxalgo_monopan` (18.3 MB, M3 only),
`libzxicamodelembed` (4.8 MB), `libzxdridlegend`, `libzxyletrans_runner`, `libzxnopan_runner`, `libzxnCpu`, `libzxnHtp`, `libzxnHtpV81Stub`, `libzxnSystem`.

Notes:
- `libzxyletrans_runner` sets `ADSP_LIBRARY_PATH` to `<models>/dsp`, and `libzxicamodelembed` dlopens `libzxalgo_styletrans`.
- `libzxalgo_styletrans` needs `libzxSceneSeg`, which reads `human_segmentation_768/lm_human_segmentation_768_pipeline` from the model directory.
  So `human_segmentation_768` (6.2 MB) must stay; my earlier list missed it.
- Libraries not in the closure: `libzxwdecoder`, `libzxicaquality`, `libzx3tone`, `libzxb2`, `libzxyletrans_cpu`, all `libmialgo_*`, `libonnxruntime`, `liblmoxruntime`, `libfullm9`.
- System libs expected at runtime: `libcdsprpc.so`, `libOpenCL.so`, `libz.so`, `libjnigraphics.so`. (`assets/lm_m9stub/libcdsprpc.so` is a 6 KB stub and isn't referenced by the decompiled code.)

**Assets:** the whole `lm_leica-v4/` directory is copied as the model dir. Keep `styletrans_params.json`, the three `.minn` models,
`human_segmentation_768/`, `dsp/libQnnHtpV81.so`, `dsp/libQnnHtpV81Skel.so` (about 46 MB). `dsp/libQnnHtpV79Skel.so` (13.5 MB) is probably droppable for the 17 Ultra; untested.
Also `lm_leica_filter_param_m10r_snapshot.bin` (1.6 MB) and `lm_leica_filter_param_m3.bin` (93 KB).

**Total: about 105 MB**, or about 118 MB with the V79 skel.

**Java to carry over:** `com.codex.lmoments.{LegendaryPostProcessor, MadridLegendary, MadridShader, LeicaMark}`, `com.codex.lmport.DenoiseFlow`,
`com.leicamoments.app.{LeicaEngine (M3/M10R paths), M3Mono, ImageUtils, DiagLog}`.
The JNI symbols in the native libs are bound to `com.codex.lmoments.*` (also `JpegMetadata.copyExif` and `RenderQueue.enter`, which have no
class in that package in this build; they only matter if called). Keep these package and class names unchanged.

## legend85: can it be fixed? (static check, no device run)

- `m9-v81.minn` (39.7 MB) is a single opaque graph in Xiaomi's `NNiM` container (inputs/outputs `input_1`/`output_1`), with an obfuscated payload.
  There is no source graph in the APK, so it can't be recompiled for another DSP version. HTP context binaries are precompiled per DSP architecture.
- The activity's own status text says graph load fails on V81. The probe prints `dspArch`, the context version and `contextCreateFromBinary`
  on the device; that output is the real evidence, and I haven't seen it.
- The working path already uses different models (`lm_leica-v4/styletrans_*`, V81 skel) that load on the 17 Ultra. Keep that as the default.
- Not pursued: reverse-engineering the container's obfuscation.
