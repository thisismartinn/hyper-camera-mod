# Port as base: feature and size evaluation (static, nothing run for the size numbers)

Port APK `Camera_Leica_Mod.apk`: 532.7 MB compressed. Sizes below are compressed APK sizes from the zip directory.

## Features of the 18 Pro Legend mode on the port

| Feature | Mechanism | In the port | Verdict |
| --- | --- | --- | --- |
| M10R, M3 | JPEG-in/out post-capture (`MadridBridge` -> `LegendaryPostProcessor`) | present, runs on the phone | keep; minimum payload 61.9 MB (P1 keep-list) |
| 35/75mm | lens/zoom stops via `AdaptiveLens`/`NezhaLensConfig` | present; Legendary session works (device test 11) | keep; zoom stops not yet checked on device |
| Depth of field toggle (`legendary_bokeh_*`) | HAL bokeh: request tag `com.xiaomi.camera.bokehConfig.request` in a vendor operating mode | UI resources exist, port log: `PORTRAIT_BOKEH_CAPS_INFO is not support`, `PORTRAIT_BOKEH_APERTURE_ABILITY_MAP is not define` | not available to a normal app through the HAL; needs a different source of depth |
| legend85 | `LegendExperimentActivity`: diagnostic for an M9 model built for DSP V85; own status says the graph fails on V81 | present, dead end | drop (60.4 MB); it is not depth of field |
| CMOS | stock capture/ISP path | not checked | to verify |

## Depth options
1. Camera extension BOKEH: the port already uses the OEM extension service (`com.android.cameraextensions`) for Legendary. Whether it lists a bokeh extension is unknown; needs a probe (`CameraExtensionCharacteristics.getSupportedExtensions`).
2. Software depth of field: person segmentation (`lm_leica-v4/human_segmentation_768`, 3.8 MB, plus `libzxSceneSeg` 2.8 MB, both in the port) and a blur composite. Subject mask only, not a true depth map, so the look differs from the stock bokeh.
3. HAL bokeh as the stock camera does it: not reachable from a normal app (vendor operating modes were rejected in device tests 8-10).

## Size plan (compressed, from the 532.7 MB port)
| Step | Removes | Result | Risk |
| --- | --- | --- | --- |
| Tier 1: assets of features that get cut | legend85 60.4, cacnet+nima (AI composition) 85.5, fullm9 30.1, port style dialog 1.1 = 177.1 MB | ~356 MB | low if their code paths are disabled; `ModelAssetCheck` must be checked |
| Tier 2: probably unused asset sets | `assets/leica-v4` 44.4 (second styletrans copy; the working path reads `lm_leica-v4`), cameralook 17.8, tone-intro 5.4, vp 5.1, live 2.1, cg 1.2 = 76.0 MB | ~280 MB | medium: each needs a reference check |
| Tier 3: native libs outside the keep-list | 70.5 MB of the 101.2 MB libs (duplicate `mialgo_*`, video/ffmpeg, document, wake-up, QR) | ~210-245 MB | medium-high: dex may load them at start |
| Resources | language/density variants of 84.8 MB res+arsc | ~150-200 MB | medium: easy to break the UI |

Floor: keep-list 61.9 + dex 41.9 + stock resources = roughly 150 MB. A realistic first target is about 200-250 MB.

## Bokeh in the stock Legend mode (correction, evidence from device logs and code)

- Stock `LegendaryModuleDevice` (`T3/c`): with the SAT dual-camera present it returns session operating mode `0x9000` (`SESSION_OPERATION_MODE_ALGO_UP_DUAL_BOKEH`),
  and it writes a `bokehRequestInfo` blob into the request tag `com.xiaomi.camera.bokehConfig.request`. Neither the 18 Pro APK, the nezha APK nor the port
  carries a bokeh/depth library (only the port's person-segmentation libs), so the blur is computed by the vendor stack, not by app code.
- The HAL log of the 17 Ultra lists a bokeh **camera extension** (`EcoEngine: ExtensionBokehRearNormal`, `FuncBokeh1xUpgraded/2xUpgraded`,
  `com.xiaomi.camera.extension.bokeh_availableStreamConfigurations`: 4096x3072, 4096x2304, 4096x1888, ...). The port already uses the extension service for Legendary.
- In a normal app the stock code finds `mSupportAvailableLegendBokehCapsInfo = false` (the caps vendor tag is not readable), so the toggle is hidden.
- Decision: use the extension BOKEH type for the depth toggle, with software segmentation as fallback. `essentialmoments.probe.ExtProbe` (tag `EMProbe`) logs the extension types
  the system offers to the app (camera ids, physical ids, supported extensions, sizes, request keys); built into the port by `scripts/port-patches/`.

## EMProbe result (device test 12, `probe.txt`, new package id)

- Camera ids seen by the app: [0, 1]; camera 0 reports physical ids [2, 3, 4].
- Camera 0 and camera 1 both offer extension types 0-4: AUTOMATIC, FACE_RETOUCH, **BOKEH**, HDR, NIGHT.
- Camera 0 BOKEH: JPEG 4096x3072, 4096x2304, 4096x1888; preview (SurfaceTexture) 1280x960, 1280x720, 1564x720 (AUTOMATIC preview: 1440x1080, 1920x1080, 2344x1080).
- Request keys for BOKEH include `android.extension.strength`, `android.control.zoomRatio`, `android.control.afRegions/aeRegions`, `android.jpeg.*`; no vendor keys.
- Where to wire it in the port: `OemExtensionSession.open(...)` hardcodes extension type 0 in two places (`getAvailableCaptureRequestKeys(0)` and `new ExtensionSessionConfiguration(0, ...)`).
  Bokeh needs type 2 and a preview surface from the BOKEH list (1280x960 for 4:3), so the session must be re-created when the toggle changes.
- The stock toggle is gated by `mSupportAvailableLegendBokehCapsInfo` (false for a normal app); it has to be forced on.

## Ground truth from the stock UIs (screenshots from the user)

- 17 Ultra stock, Leica Essential mode: zoom strip `0.6 | 1x | 2 | 3.2 — 4.3 | 8.6` ("3.2 — 4.3" is one item for the continuous optical range), an `EV` indicator on the left,
  mode strip `... Video | Photo | Leica Essential`, style chip bottom right (red Leica logo + `M9`).
- 18 Pro stock, Essential Moment: strip `0.7 | 1x | 2 | 3.2 | 6.4`, a barrel icon at the left opens "Lens effects": None / 35mm Documentary / 75mm Portrait (bokeh comes with these lens effects);
  style chip bottom right (`Iconic CCD`).
- Stock nezha device config (nezha APK, `K1()`): mode 0x100 -> [0.6, 1, 2, 3.2, 4.3], mode 0xa3 -> [0.6, 1, 2, 3.2, 4.3, 8.6]; `Z1()/s1()` Range [3.2, 4.3];
  `W0()` focal equivalents 3.2 -> 75mm, 3.7 -> 85mm, 3.9 -> 90mm, 4.3 -> 100mm.
- Why the port shows the 18 Pro-like [0.7, 1, 2, 5, 10]: `AdaptiveLens.mode()` is true for 0xa7 and 0x100, so `CameraZoomCalibration.stockOptical()` is false and the device config
  `d1()` takes the generic branch. Port patch 20 removes that gate and puts 0.6, 1, 2, 3.2, 4.3, 8.6 into `NezhaLensConfig.d1()` for mode 0x100.
  The range item and the 75/85/90/100mm labels need UI code the port's (18 Pro-era) base may not have; checked later.
- Port patch 30 drops mode 0xa7 (Pro) from the mode registry (`t3/a.d()`).

## Device test 13 and patch 21

- Result of the build with patches 20 and 30: viewfinder works, Pro is gone without a crash, but the strip was unchanged. Cause: the strip source is `T(IZ)[F`, which starts from the per-mode default
  `S(I)[F` (no case for 0x100 -> generic [0.7, 1, 2, 5, 10]); the device config `d1()` patched in patch 20 is read by a different method.
- Patch 21 returns [0.6, 1, 2, 3.2, 4.3, 8.6] from `S(I)[F` for mode 0x100.
- The app label is now "Essential Camera" (`rename_port.py` replaces the literal Chinese label `徕卡一瞬` on the application and the two launcher activities; env `APP_LABEL` overrides).
  Six other components still carry the label `徕卡风味版` and one experiment activity has its own label.

## Device test 14 (zoom strip fixed; tele lens switches only from about 3.6x) and next patches

- User: the strip now reads correctly, but 3.2x stays on the main lens (cropped) and the tele lens engages only around 3.6x.
- HAL log of the Legendary extension session: `miSAT` with `ZoomTranslator` active (`translator b_bypass = 0`), and `UpdateLogicalCameraInfoForSmartFOV() Set zoomRatioMap for camera roleId 60 failed`, `GetMaybeOpticalZoomRatio() Not find zoom ratio`.
  The extension service picks the lens from `android.control.zoomRatio` with its own thresholds; the Xiaomi vendor tags that force a lens are not in the extension's request key list.
- Result keys of the extension include `android.lens.focalLength`, so port patch 40 (`LensLog`, tag `EMLens`) logs zoomRatio, focalLength, crop and physical id twice a second to find the switching ratio.
- Port patch 50 removes the port's AI composition overlay and the tone gesture from the stock Camera activity; patch 51 deletes the assets only they use:
  `cacnet.onnx` + `nima-aesthetic.onnx` (85.4 MB) and `legend85-experiment` (60.4 MB), 145.8 MB in total.
- Correction to the size plan: `assets/leica-v4` (44.4 MB) is not a spare copy. `ModelAssetCheck` verifies and repairs it, so it stays.

## Device test 15: EcoEngine extension config and the tele switch

- `/odm/etc/camera/xiaomi/ecoMetaExtension.json` (HAL config of the camera extension service): third-party apps pass operation mode 0, the system camera a non-zero one; third-party sessions get
  role `RoleIdRear3PartSat` (64), the system camera `RoleIdRearSat` (60). Extension types map to SDK operation modes: auto 0xff17, HDR 0xff18, beauty 0xff19, bokeh 0xFF12, night 0xff0c.
- Debug properties `persist.vendor.camera.extension.debug.{auto,hdr,beauty,night,bokeh}`: value "1" selects "mapping id" mode, which routes the extension through the system camera's role 60
  (for bokeh: the system camera's bokeh camera, default off). The default (empty or 0) is the third-party role. The bokeh path on role 64 sets `aeTargetFpsRange` 12-24 (laggy preview).
- Test on the 17 Ultra: `setprop persist.vendor.camera.extension.debug.auto 1` plus a camera provider restart. Viewfinder unchanged; the tele lens now takes over at about 3.4x instead of about 3.6x.
  Revert: set the property to "" and restart the provider. Persist properties survive reboots.
- `thirdpartysnapshotjpegr.json` exists (third-party Ultra HDR capture config); the HAL also has legend/leica/legendmonopan snapshot configs and role 65 `RoleIdRearLeicaMoment` that third-party apps cannot reach.
- Not found yet: the numeric tele threshold itself. Candidates: `ecoMetaExtensionExt.json`, `satsettings.json`, `satpreview.json` in the same folder.

## Device test 15b: SAT settings of the 17 Ultra (`satsettings.json`, `ecoMetaExtensionExt.json`, pipelines)

- Tele takeover threshold in Xiaomi's own SAT config is **3.4x**, for the system camera and for the third-party role alike:
  `CameraRoleTeleCaptureCaselist` / `CameraRoleTeleLegendCaselist` switch to the tele role from zoom 3.4 (up to 8.6); `SingleOpticalZoomInfo` (the floating tele, role 20): `lowThreshold 3.4`,
  `highThreshold 4.3`, `uiZoomMin 3.2`, `uiZoomMax 4.3` (the "3.2 - 4.3" UI item); third-party: `Optical3rdZoomInfo lowThreshold 3.4`, `3rdCameraRoleTeleActive` pre-activates the tele sensor between zoom 2.8 and 3.4.
  After the property test (device test 15) the app switches at about 3.4x, i.e. the stock behaviour. No remapping of the 3.2 stop is needed.
- Third-party SAT differences: preview fusion and zoom sync are off for the third-party role (`enable3rdPreviewFusion 0`), the in-sensor zoom (`In3rdSensorZoom`) is disabled, PIP is off.
- `ecoMetaExtensionExt.json`: the extension bokeh forces `android.control.zoomRatio` to 1.00 (SDK mode 0xff12, "Bokeh1X") or 2.59 (0xff15, "Bokeh2X") on the rear roles (60, 64), so the bokeh extension ignores the app's zoom.
  A bokeh extension session is therefore a fixed-framing 1x look; a 75mm portrait look through it is doubtful (the 2X variant may not be reachable through the public extension type).
- Property `persist.vendor.camera.sdk.third.jpegr.enable` = 1 turns on the third-party Ultra HDR (JPEG_R) capture config (default off). A possible quality lever for later; the app would have to request JPEG_R.
- Pipelines: the system `SatPreview` pipeline has a Leica filter node (`com.xiaomi.plugin.mileicafilter`); `ThirdNormalPreview` has none (LDC, face align, skin beautifier, gesture effects, ASD).
  `ThirdPartySnapshotJpeg` is a plain JPEG encode. The stock Legend preview look is applied in the HAL for the system role; the port reproduces it with `PreviewTone`.

## Carousel build (patches 60 and 61)

- The 18 Pro's legend component (`r2.B`) lists M3, M10R (label `legend_cmos`, i.e. the stock UI's "CMOS") and M9 (`legend_ccd`, "Iconic CCD"); the port's (`r2.C`, the 17 Ultra list) has M3 and M9 only, and M10R is offered by the port's own dialog (`LeicaV43Ui`).
  The capture hook (`MadridBridge`) reads the style through `getComponentValue`, so a style chosen in the stock carousel reaches the M10R/M3 processing.
- Patch 60 replaces the gutted `initView` of the style selector fragment (`c6.d`) with the stock one, translated from the 18 Pro build (class shift `c6.c -> c6.d`, adapter `c6.f -> c6.g`, decoration `c6.d -> c6.e`,
  listener `C3.a -> E1.C1`, component `r2.B -> r2.C`, `r2.n1 -> r2.o1`, lambdas `X.i` case 2 -> `M9.C` case 2 and `Gs.k` case 6 -> `X.h` case 2). Resource ids are resolved by name from `public.xml`
  (in the port they are 2 lower than in the 18 Pro). Title from the component, sub title empty, accessibility announcement dropped.
- Patch 61 makes the list M3 and M10R, default M10R.
- With patches 50 and 51 the APK is 388,039,068 bytes (from 533,939,106). Not run on a device yet.

## Style number correction (patches 62 and 63)

Reading the port after the carousel build showed that the stock carousel alone does not select the processing: `LegendaryPostProcessor.process` calls `MomentBridge.process` first, which renders with the style
number from the preferences file `lmoment_v101` (key `style`; 0 original, 1 M3, 2 M9, 3 M9+, 4 M10R, 5 M4, 6 M13), default 8 = the full M9 pipeline (`FullM9Ui.choice`); `BackgroundCapture.eligible` hands a shot with style 8
to the background M9 service before `MadridBridge.process` (which uses the component value) runs. Patch 62 makes the default 4 and syncs the number from the carousel selection (`StyleSync`); patch 63 stops
`BackgroundCapture.attach` (notification prompt and background service start). `assets/fullm9` is unreachable now but stays until M10R is verified on the device.
