# Hook map: what the port changes in the stock camera

Static reading of the decompiled port. "Mode 256" is the Legendary mode id (`MomentCaptureChain.enabled()` is `Z.f31522a == 256`).
Nothing here was run on a device. Stock classes are obfuscated and differ per build, so call sites are given by file where useful.

| Hook class (`com.codex.*`) | Role | Called from (stock) | Needed for M10R only? |
| --- | --- | --- | --- |
| `leicaapp.MomentCaptureChain` | Switch in front of capture: if mode 256, builds requests/sessions/readers through `SoftwareRaw`; otherwise `CameraCompat`. | ~28 capture-pipeline files in `l9/*`, `i9/f`, `th/C6469c`, `m9/AbstractC5107a`, `ma/*`, FaceUnity/QcomRaw2Yuv/VirtualCamera reprocessors | No: this is the capture route for the 17 Ultra, not the M10R look |
| `leicaapp.SoftwareRaw` | Software RAW path: forced/tele sensor ids, own photo reader, request targeting | via `MomentCaptureChain` | No (capture quality / lens routing) |
| `leicaapp.CameraZoomCalibration` + `AdaptiveLens` + `NezhaLensConfig` | Discovers real camera ids and zoom markers; "nezha" (`Build.DEVICE`) is treated as stock-optical; feeds 35/75mm zoom stops and lens selection | `Kr/i`, `j9/*`, `r2/B0`, zoom UI classes, `com/android/camera/ui/a`, `data/data/k` | **Yes for 35/75mm legendary**, no for M10R look |
| `leicaapp.MadridBridge` | Post-capture hook: for mode 256 replaces the JPEG with `LegendaryPostProcessor.process`; also runs `PalettePostProcessor` and `OriginalWatermark` for other modes | `Camera2Module` | **Yes: this is the M10R entry point** |
| `leicaapp/lmoments.LegendaryPostProcessor` / `leicamoments.LeicaEngine` / `MadridLegendary` / `MadridShader` | Style pipeline (M3/M9/M9P/M10R/M4/M13); see `m10r-port-analysis.md` | `MadridBridge`, `MomentBridge` | **Yes** |
| `lmport.MomentBridge` | Legend Moment style list/picker for Gallery edits (ORIGINAL, M3, M9, M9P, M10R, M4, M13, ADAPTIVE), badge | `Camera`, `CameraActivity` | Partly: style picker, can be cut to M10R |
| `lmport.PreviewTone` | Preview-tone shader uploads | ~25 `Tu/*`, `Uu/*`, `ShaderManager` | No (preview look) |
| `leicaapp.LeicaV43Ui` | The port's own style dialog | `c6/d` | No (stock UI is wanted) |
| `leicaapp.OemExtensionSession`, `AiCompositionController`, `LowLightCapture`, `HdrGainmaps`, `PalettePostProcessor`, `OriginalWatermark`, `fullm9.*` | Extra features of the port (OEM extension capture, AI composition, low-light, HDR, palettes, full M9) | `Camera`, `Camera2Module`, others | No |

## Reading

- The M10R look needs one hook on the stock side: the post-capture call in `Camera2Module` (`MadridBridge.process/snapshot`).
- 35/75mm legendary on the 17 Ultra depends on the lens/zoom discovery hooks, because the stock 18 Pro build expects the 18 Pro's camera layout.
  Whether the stock code alone works on the 17 Ultra is untested.
- Capture routing (`MomentCaptureChain` / `SoftwareRaw`) may be required for CMOS-quality input on the 17 Ultra; that is the least certain item.
- Depth UI: no `com.codex` hook touches it, so the stock depth UI code runs as in the 18 Pro build.

## "Essential only" scope (proposal, to confirm)

Keep (confirmed): photo, Legendary with the stock Legend Moment UI and two styles, M10R and M3 (black and white), 35/75mm, depth/portrait, CMOS mode.
Cut: video modes, AI composition, palettes, M4/M9/M9P/M13 styles, fullm9, mono, OEM-extension session, port's own dialogs, extra modes.
Cutting stock modes safely means editing the mode registry smali; it should be done in the build step, not by hand.

## M3 cost

M3 uses the same JPEG-in/JPEG-out route (`LegendaryPostProcessor.processM3`: `applyOriginalFilter` with `lm_leica_filter_param_m3.bin`
(93 KB), then `applyMonochrome` through `libzxnopan_runner.so` / `libzxalgo_monopan.so`). Adding M3 to the keep-list adds about 18.4 MB
(`libzxalgo_monopan` 18.3 MB, runner 9 KB, bin 93 KB), taking the estimate to roughly 112 MB. Its native dependencies are not yet
checked with `readelf`. `M3Mono` (Java) post-processes the output.
