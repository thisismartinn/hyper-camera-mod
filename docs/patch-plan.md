# Patch plan: 18 Pro camera + M10R/M3 (essential modes only)

Base: `Mi18Pro_6.8.002090.2.apk` (`com.android.camera`, versionCode 680020902). Static analysis only; nothing below has been built or run on a device.
Smali anchors were found by diffing apktool output of the port and the 18 Pro APK. Names are obfuscated and differ between builds, so
every patch must match by structure (the "anchor" column), and the CI step must fail loudly if an anchor is not found exactly once.

## Findings that shape the plan

- The port is `com.kobbin.leica.compatccc` v2.0.0, not `com.android.camera`; it is an ordinary user app built from the same camera lineage.
  The 18 Pro APK is the system package. Installing it next to the stock camera needs a package rename (P0).
- Stock Legendary mode already exists in the 18 Pro build (`features/mode/legendary/{LegendaryEnter,LegendaryModule}`, mode id `0x100` = 256).
- The port adds only two hooks to the capture/save path plus capture-routing hooks (`MomentCaptureChain`, `SoftwareRaw`) that this plan leaves out at first.

## Patches

| # | Patch | Anchor (18 Pro smali) | Port equivalent |
| - | ----- | --------------------- | --------------- |
| P0 | Rename package in `AndroidManifest.xml` (`com.android.camera` -> a new id), fix provider authorities, custom permissions and any hard-coded `com.android.camera` strings used for intents or shared prefs. Re-sign with a CI-generated key. | manifest | port manifest |
| P1 | Add native libs (14 files, 56.5 MB) and assets (`lm_leica-v4/*`, `lm_leica_filter_param_m10r_snapshot.bin`, `lm_leica_filter_param_m3.bin`) | `lib/arm64-v8a/`, `assets/` | see `m10r-port-analysis.md` keep-list |
| P2 | Add new dex with our own small Java: `com.codex.lmoments.LegendaryPostProcessor` and `MadridLegendary` (only the `native` declarations the .so files bind to, plus a M10R/M3 chain), a metadata writer for `legendmode`, the vignette, and `MadridBridge` (`process`, `snapshot`). Compile in CI with javac + d8. | new `smali_classesN` | `com.codex.lmoments.*`, `leicaapp.MadridBridge` |
| P3 | Call `MadridBridge.process(Sh/t)` first thing in `t7/d.a(Sh/t)V`, right after the `parallelTaskData` null check (the port also calls `BackgroundCapture.handoff` there; skip it) | `t7/d.smali` `.method public final a(LSh/t;)V` | `t7/d.smali` line ~60 |
| P4 | Call `MadridBridge.snapshot(...)` in `Camera2Module` right after `iput p0, p1, LSh/a;->g:I` that stores `mModuleIndex`, following the `getParallelTaskDataParameter` call (registers there differ from the port: pass `tVar` and the style component only) | `Camera2Module.smali` ~line 14340 | ~line 14276 |
| P5 | Style choice: keep stock Legend Moment UI; map its picker to two entries, M10R and M3. | style component for mode 256 (class `r2.C` in port) | `MomentBridge` list |
| P6 | Strip non-essential modes by editing the registry (`const-class` list) and its drawer entries; keep photo, Legendary, depth/portrait, CMOS, 35/75mm. | `t3/a.smali` (has `const-class ... LegendaryEnter`) | n/a |
| P7 | `Sh/t` needs two extra fields only if we want the port's data flow (`legendaryStyle`, `legendaryPreviewResult`); our `snapshot` can use a static holder instead, so skip them. | `Sh/t.smali` | fields in port |

## Deliberately left out of v1

- Capture routing (`MomentCaptureChain`, `SoftwareRaw`, `CameraZoomCalibration`, `AdaptiveLens`, `NezhaLensConfig`): they change how the 17 Ultra captures and which lens ids are used.
  The first build tests whether the stock 18 Pro capture and zoom code works as is; add them back only where a test shows a need (35/75mm is the likely one).
- `PreviewTone`, AI composition, palettes, low-light, HDR extras, fullm9, legend85, OEM-extension session, the port's own dialog.

## Test order (each step on your phone)

1. Build with P0 + P1 only: does the 18 Pro camera install and open on the 17 Ultra? (Biggest unknown; the port's own `compat` handling may be needed.)
2. Add P2-P4: does a Legendary mode photo come out as M10R, with the `legendmode` tag in Gallery?
3. Add M3 style and the picker (P5).
4. 35/75mm legendary, depth UI and CMOS mode: check each; add back capture-routing hooks where they fail.
5. P6 mode stripping last, after features work.

## Risks

- The 18 Pro build runs on 18 Pro camera and ISP assumptions. The port's routing classes exist for a reason; step 1 or 4 may force part of them back.
- P0 (package rename) can break features that check the package name or system signature (permissions, providers, Gallery integration).
- Anchors differ per build. A different 18 Pro version means re-deriving P3/P4.
- Xiaomi's libraries and models are bundled in the output, so builds stay private: no public releases, artifacts, or committed binaries.

## CI

Extend `.github/workflows` with a private-repo-only build job: fetch inputs, apktool decode, apply patches (each anchor must match exactly once),
compile our Java with javac + d8, add libs/assets, rebuild, zipalign, sign with an ephemeral key, upload with a short retention.
The job refuses to run when `github.event.repository.private` is false.

## Decisions needed

1. **Own Java vs copying the port's classes (P2).** Recommended: write our own small orchestration (clean, small, no Xiaomi Java copied).
   Alternative: copy the port's smali, faster but drags in M9/ONNX dependencies.
2. **New package id for P0:** `com.martin.essentialmoments` (decided).
3. **Repo made private:** done; access re-checked after the change.

## Own-code details (decided: write our own, validate against the port)

M10R chain to reproduce exactly (from `LeicaEngine.processM10R` and `LegendaryPostProcessor`):
decode to mutable ARGB_8888 sRGB and clear the Ultra HDR gainmap on API 34+ -> LUT `filter(bmp, m10r.bin, 200, 5500, 1.0, 0)` -> rotate portrait to landscape
-> `applyStyle(..., rotation, 200, 5500)` -> `applyWarmOriginalFilter(bmp, m10r.bin, 200, 5500, 1.0, uptimeMillis % 60000, 0.6, -0.95, 0.3)` -> vignette 0.3
-> JPEG quality 95 -> copy source EXIF -> `legendmode` metadata. Any failing step returns the previous JPEG unchanged (silent fallback).
M3: `applyOriginalFilter(bmp, m3.bin, 200, 5500, 1.0, t)` then `applyMonochrome`, then `M3Mono`.
`DenoiseFlow.begin` is only called from the Gallery re-edit path (`MomentBridge.render`), so the capture path needs no `libleicadenoise`.
Validation: run the same JPEG through the port and through our build and compare the outputs before trusting ours.

## Build job status (P0 + P1)

`.github/workflows/build-camera.yml` (private repos only) runs `scripts/build.sh`: apktool decode of the 18 Pro APK -> `rename_package.py` (P0)
-> `add_payload.py` with `keep-list.txt` (P1) -> apktool build -> sign (your keystore from secrets `SIGNING_KEYSTORE_B64`, `KEYSTORE_PASS`, `KEY_ALIAS`,
otherwise an ephemeral key, which means uninstall before each new build).

Tested locally on the real APKs: the build completes, the output is a valid zipaligned v3-signed APK (~261 MB), the manifest has package `com.martin.essentialmoments`,
`extractNativeLibs=true`, no `original-package`, 23 permissions/authorities renamed (all found in the manifest and code strings), and the 14 libs and 10 asset files are packaged.
Not tested: installing or running it on a device. Known leftover: the manifest still references `com.android.camera.permission.CAMERA_LAUNCH`, which the stock app declares (harmless if unheld).

### Fix after the first device test

First install crashed at launch: `ClassNotFoundException: com.martin.essentialmoments.settings.CameraSettingsSearchProvider`. The provider's authority
string equals its class name (`com.android.camera.settings.CameraSettingsSearchProvider`), and `rename_package.py` renamed the class name in the manifest too.
Fix: names that are also classes in the smali are now renamed only as authorities (`android:authorities=` and `://` URIs). The script also checks that every
manifest component class (activity, service, receiver, provider) resolves to code after the rename, and fails otherwise.

### Device test 2 and 3: version message, then privacy-dialog loop

- **"The Camera version you're using isn't compatible with your device model"** (log: `MCAM_ActivityBase: on APK version error`): the app loads a per-device class by codename from a name-hash table
  (`Eu.f2.l()` -> `com.mi.device.<Name>`); the 18 Pro build only has `Madrid`. On HyperOS an unknown codename sets the error flag (`Pe.b.O()`), and `Camera.es` shows the message (handler message 11) and closes.
  Patch P8 (`scripts/patches/device_config.py`) uses `madrid` for that one lookup, as the port does.
- **MIUI privacy screen flashing, then closing:** the camera launches `miui.intent.action.SYSTEM_PERMISSION_DECLARE_NEW` (`SystemAppPermissionDialogActivity`, a system-app dialog)
  about 175 times in 6 s. The CTA policy selector `Th.c.a()` picks it because `Pe.b.I0()` is true on Xiaomi phones; a non-"agree" result calls `attr_cta_disagree` and `finish()`.
  The camera's generic CTA implementation (`Eu.t1`, intent builder returns null) skips the dialog. Patch P9 (`scripts/patches/cta_policy.py`) forces `I0()` false at that one call.
  The cause of the dialog's non-agree result for a non-system app is inferred (not shown in the log).

### Device test 4: crash in `SideFadingLayout.dispatchDraw`

`NoSuchMethodException: android.graphics.Canvas.saveUnclippedLayer [int,int,int,int]`: the three edge-fade views (`SideFadingLayout`, `SideFadingSpringBackLayout`,
`SideFadingMiuiRecyclerView`) reflect on hidden Canvas methods (`saveUnclippedLayer`, `restoreUnclippedLayer`), which a normal app cannot use
(log: `hiddenapi: ... api=max-target-o ... using reflection: denied`, target SDK 36). The same code is in the port, so the port presumably gets hidden-API access from the test phone's setup (root/LSPosed);
that is not confirmed. P10 (`scripts/patches/side_fade.py`) rewrites their `dispatchDraw` to only call super, which skips the edge fade. Other hidden-API calls the camera makes
(`Window.setExtraFlags`, `Surface.setInverseDisplayEnable`, `ActivityThread.setFootprintFlag`, ...) are denied too but the app handles them.

### Device test 5: UI loads, black viewfinder, touch frozen (full log + tombstones)

- The app starts (no crash in the latest run). The preview is black because **no camera can be opened**:
  `getCameraIdList: cameraIdList=[0, 1], usableCameraIdNum=9` -> `Some camera id may be lost` -> `All available camera ids: []` -> `not to open camera when not initialize camera list` (`MCAM_OpenCameraCallable`, `KEY_OPEN_CAMERA_FAIL`).
- Cause: `v6.b.M(CameraManager, boolean)` accepts the standard `CameraManager.getCameraIdList()` only if its length equals `persist.vendor.cameraid.totalnum` (9 on this phone). A normal app is given only `[0, 1]`;
  the system camera gets all ids through hidden `getCameraIdListNoLazy` (denied to normal apps).
- The port replaces that method with `AdaptiveLens.enumerate(manager, null, 0)` (`com.codex.leicaapp`), which builds the lens list from the visible ids and their characteristics; ~25 other stock call sites also call `AdaptiveLens` / `CameraZoomCalibration` / `MomentCaptureChain`.
  So the capture/lens layer left out of v1 is required on this phone, not optional. Once it is added, the 18 Pro base is essentially the port.
- Tombstones in the zip are unrelated: 5 of 8 are `org.cromite.cromite` (a browser), 3 are `vendor.qti.camera.provider-service` from 2026-10-21 (earlier experiments); none is from the test run.

### Device test 6: P11 gets past the camera list; crash in `Camera.onCreate`

`NoSuchMethodError: No static method setupGlobalVendorTagDescriptor()V in class android.hardware.camera2.impl.CameraMetadataNative` at `v6.d.a` (called from `Camera.fs` -> `onCreate`).
The camera calls the hidden static method directly (guarded by `H8.c.k()`, true on HyperOS) in `v6.b.Q` and `v6.d.a`; a normal app cannot link it. The port has neither call (only a log string in `v6.k`).
P12 (`scripts/patches/vendor_tag.py`) deletes both calls; the build fails unless exactly two are found.

### Device test 8 (with `hidden_api_policy 1`): touch works, viewfinder only in 200MP mode

With hidden-API access on, the app runs. Camera `0` opens and the photo-mode (mode 163) session configures (`onConfigured`), but every preview request fails:
`CameraDevice-JV-0: Device error received, code 3 (ERROR_CAMERA_REQUEST)` 374 times, so no first frame ever arrives. The HAL says
`chimcxstaticpolicy: GetRecommendedState() Invalid converted request - activeCameraMask 0 masterIndex 1` -> `TranslateL2PCamState() Failed to get recommended states for physical cameras`
-> `ExecuteUsecaseRequestObjectCreation() ... Error: 8`. Modes 254 (operatingMode 0x0) and 175 (200MP, `PixelModule`, 0x9004) get a first frame.
The app also reports `ComponentRunningSwitchZoom: List is empty`, `wide camera is lost` and offers the 18 Pro's zoom stops `[0.7, 1.0, 2.0, 3.2, 6.4]` (the 17 Ultra's are 0.6, 1, 2, 3.2, 4.3, 8.6).
The HAL lists the 17 Ultra's sensors as `nezha_semco_ovx10500u ... wide` (50MP main) and `nezha_semco_s5khpe ... tele` (200MP).
Hypothesis: the photo-mode requests carry 18 Pro (madrid) settings that the multi-camera policy of this HAL rejects; the port's lens layer (`AdaptiveLens.apply`) strips vendor keys and fixes zoom per camera.
P13 (`request_hook.py` + `java/essentialmoments/compat/Compat.java`) routes all 70 `CaptureRequest.Builder.build()` calls through one static method that logs each distinct request (tag `EMCompat`) so the requests of mode 163 can be compared with modes 175/254. Diagnostic only; behaviour is unchanged.
Build chain addition: `scripts/java_to_smali.sh` compiles `java/` with javac + D8 (r8 8.9.35) against android-36 and converts it to smali (dexlib2 via the apktool jar).

## Device test 9 (P13 diagnostic build, log full.txt)

- Photo mode (module 163, 3 streams: 4096x3072 JPEG + 1440x1080 YUV callback + preview, op mode 0x9005):
  first three attempts fail at session configure. HAL: multicamera usecase init fails
  (`AppModule read failed, pData is NULL`, `get xiaomi.snapshot.imageName fail`, UsecaseZSL/Raw2YUVHDR prune
  failed -> `AlgoNormal CreateUsecaseObjectFail`, camera 6 = logical).
- Later 163 sessions configure, but every preview request is rejected: `GetRecommendedState() Invalid converted
  request - activeCameraMask 0 masterIndex 1` (571 lines, ~30/s), ERROR_CAMERA_REQUEST (code 3).
- Legendary (256) configures (2 streams) and is rejected the same way. 200MP (175, op mode 0x9004) works.
- App side: `wide camera is lost`, `ComponentRunningSwitchZoom: List is empty!`, zoom stops [0.7,1,2,3.2,6.4]
  (madrid config), focal map {17.2=400}, no PORTRAIT_BOKEH_ZOOM_RATIO_MAP, smart-FOV tag null.
- Requests differ between 163 and 175 only in module id and xiaomi.* flags; zoomRatio 1.0, sat.targetzoom 0.0,
  userZoomRatio 1.0 in both, so the HAL's multi-camera policy input is not visible in the request keys.
- The nezha stock app has no per-device Nezha config class (only ddfConfig); the madrid config is the likely mismatch.

## P14 (wide camera id fallback)

Device test 9 shows `wide camera is lost` and an empty zoom item list. `Kr.c.c()` returns -1 when role 0 is missing from the role map (the 17 Ultra's
main back camera reports role 64) and the `persist.vendor.camera.sensorffrlist` property is unreadable. The stock nezha app has the same code
(`Wr.c.c()`), so the stock app presumably gets role 0 or the property. `45-wide-id.sh` turns a final -1 into camera 0. Not confirmed to affect the HAL's
`activeCameraMask 0` rejection; it is the first step to see whether the app's zoom/lens layer then drives the request differently.
The nezha stock app has no per-device config class either, so there is no Nezha table to copy; the zoom stops [0.7,1,2,3.2,6.4] still come from the borrowed madrid config.

## Device test 10 (P14 build, log_modes.txt)

- `wide camera is lost` is gone, but `ComponentRunningSwitchZoom: getItems(): List is empty for mode 256`, `applyTargetZoom:0.0` and 143x
  `Camera2CompatAdapter: getCapabilities(): return null for camera: -1` remain: the app cannot resolve lens (physical) camera ids.
  Logical camera 0 reports physical ids [2,3,4]; a normal app is not given those ids, so the lens/zoom layer has nothing to work with.
- The camera HAL (`vendor.qti.camera.provider-service_64`) crashed twice while the app configured photo-mode sessions:
  SIGABRT `Scudo ERROR: corrupted chunk header ... double free` in `ChiFeature2Base::PruneUsecaseDescriptor -> PrunedUsecase::~PrunedUsecase`
  (via `ChiMulticameraBase::Initialize` in `configureStreams`), and a SIGSEGV null deref in `CamX::Session::CSLSessionMessageHandler`.
  After a provider restart every multi-camera mode (163, 256, 167) still gets `activeCameraMask 0` / ERROR_CAMERA_REQUEST; only 175 (200MP) shows frames.
- Conclusion: the 18 Pro app's photo-mode stream setup and lens handling do not fit the 17 Ultra's multi-camera HAL; the port has its own lens layer
  (AdaptiveLens, NezhaLensConfig) for exactly this.

## Direction change: the port is the base (stage A: rename only)

Device test 11 (port log): the port (`com.kobbin.leica.compatccc`, a normal third-party app) runs without hidden-API access. Legendary (256) uses
a camera **extension session** (`com.codex.leicaapp.OemExtensionSession`, "OEM automatic session ready"; operating mode 0x0; 0x1005 photo stream
4096x3072 + 1440x1080 preview) and Pro (167) a normal session with operating mode 0x8003 (JPEG 4096x3072). No activeCameraMask errors, no HAL crashes.
The 18 Pro base uses vendor operating modes (0x9005/0x9008) a normal app may not use, so the base is switched to the port (P0-P14 stay in the repo
for the 18 Pro build, unused by `build-port.sh`).
Stage A (`scripts/build-port.sh`, workflow `build-port.yml`): rename only. `rename_port.py` replaces the port package string in manifest, res xml, smali and
apktool.yml (10 files; none in native libs). Local rebuild: 533,939,106 bytes, no leftover old package in manifest, resources.arsc or dex.
Next: confirm it runs under the new package, then stage B (remove Pro, keep Legendary with M10R/M3, 35/75mm, CMOS) and stage C (size).
