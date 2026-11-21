# Capturing the unfiltered picture (17 Ultra camera 6.7, research in progress)

Follows [camera-reedit-injection.md](camera-reedit-injection.md). The injection that exists today (module HyperPaletteMod in `xiaomi-camera-mod`) uses the saved photo as its own source and a neutral Palette, so the editor's pad starts at 0 and the camera's own filter and Palette values are not restored. Restoring them needs the picture **before** the filter. Read from Camera 6.7.000500.0; nothing was run.

## What is known **[code]**

- Each shot builds a `com.xiaomi.camera.mivi.filter.MIVIRenderTag` (`Camera2Module.getParallelTaskDataParameter` and a few other callers in `n9`, `o6`, `Up`, `Mp`, `h4`). Its `initParams` fills `mCandyParams` (an `ArrayList<String>`) from `TagForCandy`: `getFilterCandyParams`, `getCvFilterCandyParams`, `getPictureStyleCandyParams` (the `@StyleAdjustEffect;Algos=...;SharpenIntensity=...;ContrastIntensity=...;SaturationIntensity=...` string), `getToneCandyParams`, `getVibranceCandyParams`, `getPortraitCandyParams`, `getHdrColorRepCandyParams`, `getTiltCandyParams`.
- The same object holds `mFilterId`, `mFilterDegree`, `mGeneralFilterId`, `mCvFilterEffectId`, `mCamStyleUsedName`, `mIsCustomLut`, `mLutBitmaps` (the LUT images) and `mLutNames`.
- Those strings are the format the editor's re-edit data uses for its colour parameter (`@CubeLutEffect;...@CvEffect;...@@StyleAdjustEffect;...@BlackMistEffect;...`), so the **real filter and Palette values of a shot can be read at capture time** and written in without conversion.
- The filter is applied **inside the camera app**: `A4.r0.run` (a Runnable) is a GL step, log tag `YuvProcessor`, that binds a `HardwareBuffer` as a texture (`JniGraphicBuffer.bindTexId`), copies the input (`CandySDK` script `CopyInput@`), uploads each LUT bitmap (`CandySDK.f(int, Bitmap)`), runs the candy script (`CandySDK.c`) and releases the texture. Its data comes from an `o3.e` object (field `c` is the input `android.hardware.HardwareBuffer`, `m`/`o` the candy parameter and LUT lists, `g` the size). So the unfiltered YUV frame exists just before that step.

## What is not known

- Where `o3.e` is created and whether the input buffer is still readable from Java at that point. A `HardwareBuffer` cannot be read from Java directly (only through `ImageReader`/`Image` planes or native code), so the source `Image` (or the code that wraps it) is what to find.
- How the filtered output reaches the saver (`n7.f.c` takes an `android.media.Image`, `W8.e.e` a byte array) and how to match a captured frame and its tag to the file that is saved later (a timestamp, a task object, or order).
- The cost: a full-resolution frame is about 18 MB of YUV; embedding needs it as JPEG or HEIC. The editor accepts a whole HEIC as the source (as the 18 Pro writes it); whether it also accepts a JPEG is not checked.
- The editor filter id for the camera's filter (the editor wants an id it can resolve locally; the 18 Pro writes 58 for its preset, the camera's own id for it is 655447). No mapping table was found.

## Why it is risky

The copy has to happen on the capture path (a GL thread), where a mistake can slow or break shots, so it would need to be a separate, switchable step with the neutral injection as the fallback.
