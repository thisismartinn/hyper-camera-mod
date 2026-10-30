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
