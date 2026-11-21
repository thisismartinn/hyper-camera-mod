# Media Editor findings: Legend M10R (cloud) and Palette re-edit

Static analysis of the Media Editor APK `com.miui.mediaeditor` 2.10.40.7 (versionCode 210994070), the build that ships the Palette pad on the Xiaomi 18 Pro, plus a direct parse of six original 18 Pro HEIC files (camera 6.8 era, shot 2026-11-21). Nothing was run on a device. Class names are the obfuscated names in that build and will differ in other builds.

Each claim is marked **[code]** (read in the dex), **[file]** (read directly from the sample files) or **[inferred]** (a reading, not confirmed). Section 7 lists what is still unknown. See also [m10r-port-analysis.md](m10r-port-analysis.md) for the camera-side port.

## 1. How the editor decides a photo is a Legend photo

The resolver is `lv/t0` (`LegendaryVersionResolver`). It returns a `LegendaryModeInfo(version, type, ...)`. The type enum is `legendary/e`:

| Enum | Name string | Meaning |
| ---- | ----------- | ------- |
| `c` | `Legend.MONOPAN` / `M3` | Monopan |
| `d` | `Legend.M9` / `M9` | CCD |
| `e` | `Legend.M10R` / `M10R` | CMOS |
| `f` | `Legend.TELEPHOTO_CLOUD` | telephoto cloud (`Legend.zoom` / `Default.zoom`) |

**[code]** Two EXIF generations are read, V2 first:

- **V2 (MakerNote).** Keys `MomentVersion`, `MomentType`, `MomentSubMode`, `MomentPro`, plus `depthMapVersion`. Needs `MomentVersion >= 2`. `MomentSubMode`: 1 = M9, 2 = M3, **3 = M10R**. `depthMapVersion >= 4` sets a boolean in the mode info (read here as a depth/bokeh-capable flag; the name is not in the code).
- **V1 (`legendmode` byte).** Only 1 = M9 and 2 = M3. **M10R cannot be expressed in V1**, so a photo with only the old `legendmode` tag can never resolve to M10R.

So the first requirement for M10R is a V2 MakerNote with `MomentVersion >= 2` and `MomentSubMode = 3`.

The render variants are in `legendary/g`: `M3_NORMAL`, `M3_BOKEH`, `M9_NORMAL`, `M9_BOKEH`, `M10R_NORMAL`, `M10R_BOKEH`. **[inferred]** `_BOKEH` needs depth data in the photo.

On export `cf/x` (`LegendExifTagHandler`) clears or keeps these tags (`clearLegendTags`, `handleExportTags`), so an edited copy can lose its Legend status.

## 2. M10R renders in the cloud

The Editor sends the job to a Xiaomi server (confirmed by testing on an 18 Pro: M10R runs in the cloud).

**[code]** Flow:

1. `LegendaryActivity` (action `com.miui.mediaeditor.action.legendary`) calls `LegendaryViewModel.renderPicByLegendaryType`, which enqueues through `LegendaryJobManager` (`rv/r`).
2. Upload through `/aiPhotoCloud/api/file/upload` or `/aiPhotoCloud/api/file/batchUploadByByte`.
3. Create the task: `/aiPhotoCloud/api/legendV2/create` (`CreateLegendV2TaskParams`).
4. Poll `/aiPhotoCloud/api/legendV2/getResult`; list with `/legendV2/list`. V1 has `/legend/create`.
5. Result entity `CloudLegendResult`: `taskId`, `createTime`, `status`, `message`, `imgUrl`, `requestType`, `progress`, `remaining_time_seconds`, `current_step`, `errCode`.
6. Retry and cancel use `RetryLegendTask*` and `ChangeLegendTaskStatus*` (the latter carries an OAID).

`LegendCloudConfig` only holds timeouts (`timeOut`, `maxInterval`), no per-mode switches.

A local part also exists: `LegendModeSdkLoader` downloads a `legend_mode` resource directory, and `liblegend_refine_jni.so` / `liblegendrefine.so` do the refine and clean steps (`legend_clean_v8`, `legend_zoom_clean_v1`). Rendering shows an error if the SDK download fails.

## 3. What is needed before the cloud job runs

**[code]** Client-side gates in order:

1. The photo resolves to M10R (section 1).
2. User agreement (CTA). `checkXmLegendCloudEntryIfNeeded` stops with "CTA not allowed" unless the agreement was accepted. If it was not, the editor launches the Xiaomi AI app (`com.miui.voiceassist`) to get it (`ensureXiaoaiCta`, `launchXiaoaiForCta`).
3. A signed-in Xiaomi account ("CTA agreed, check login").
4. Network.
5. The legend SDK resources downloaded.

**[code]** Quota (the "VIP" part). `am/g` (`AiPointsRepository`) fetches a billing pre-check (`PreCheckBillingResult`: free count, first-sale month, points, deadline). The editor shows a hint such as remaining count before render. Server errors map to `fx/a` including `QUOTA_EXHAUSTED_FREE` and `QUOTA_EXHAUSTED_MEMBER`. The upgrade page is `https://api.miclaw.xiaomi.com/h5/vip?source=mediaeditor_legendary_upgradevip`, opened in `com.miui.voiceassist` (`AiWebActivity`).

So "M10R-VIP" is a Xiaomi AI membership/points quota on the account, checked by the server. **[inferred]** A photo cannot make itself "VIP"; the photo only has to be recognised as M10R. Whether the server also checks account region or device is **not visible in the client**.

## 4. Implication for this repo (the `legendmode` writer)

[m10r-port-analysis.md](m10r-port-analysis.md) says `LeicaMark.mark(jpeg)` writes `legendmode=1` (tag 0x88B0). Against the editor's resolver above:

- `legendmode=1` is read as **M9**, not M10R (V1 table, section 1).
- To be recognised as M10R the file needs the V2 MakerNote (`MomentVersion >= 2`, `MomentSubMode = 3`). V2 is checked first, so it wins over a stale `legendmode`.
- **[inferred]** A photo tagged only with `legendmode=1` would open in the editor as an M9 photo and be sent as M9. This is untested.
- Where the camera writes the MakerNote `Moment*` keys (and their binary layout) is not traced yet. None of the six sample files is a Legend shot, so none carries a MakerNote (see section 5); an M10R original is needed.

This is the answer to the open item "trace where `legendmode` is written", from the reader's side: the reader needs more than `legendmode`.

## 5. Container format of an 18 Pro HEIC original **[file]**

Parsed from six originals (3072x4552 including a baked watermark band; 4096 + 456 px). All use the same layout.

`ftyp` brands: `heic`, `mif1`, `heic` (no Xiaomi brands in these originals).

HEIF items (ids start at 10000):

| Item | Count | Content |
| ---- | ----- | ------- |
| `hvc1` | 54 | image tiles |
| `grid` | 1 | the primary image (grid of the tiles) |
| `Exif` | 1 | 0.7-1.2 MB. Not plain Exif: a JPEG-style segment stream (below) |
| `edit` | 0 or 1 | **only present on photos with Palette/re-edit data.** 1.2-1.4 MB |
| `XMDD` | 1 | zlib-compressed (`78 da`), 0.3-0.4 MB |
| `XMDB` | 1 | opaque, high entropy, 0.1-0.2 MB |
| `mime` | 1 | XMP (`application/rdf+xml`) |
| `User` | 1 | a zip with `userConfig.json` (watermark settings: frame, time/model/exif switches, picture size, GPS text) |

The `Exif` item holds, in order: APP1 `Exif` (about 12-16 KB), APP2 ICC, APP5 `XMI Camera` (Xiaomi camera data, opaque), optional APP4 `QTI Debug` (Qualcomm), then a long APP2 chain tagged `XMTH` (0.6-1.2 MB, opaque).

Private Exif tags seen, same on all six:

- `0x9999`: JSON `{mirror, sensorType, Hdr, OpMode (36866), smallPicture, AIScene, filterId, zoomMultiple}`. `filterId` is 66048 on the plain shots and **655447 on the two Palette shots**.
- `0x889e`: JSON `{buildDevice, deviceType, filterName, version (4), waterLogo, waterName, ...}`. `filterName` is stored with literal `?` replacing non-ASCII characters, so the style name cannot be read.
- `0x889d` = `Madrid` (theme); `0xA661` = `163`. Other camera tags `0x889a`, `0x889f`, `0x8889` (`HDR`), `0x88a3` (`{}`).
- No `0x927C` MakerNote and no `0x88B0` (`legendmode`) tag: these are ordinary Photo shots, not Legend.

### XMP marker for re-edit data

The two Palette shots have, in the XMP item, an extra block:

```
xmlns:micamedit="http://ns.xiaomi.com/photos/1.0/camera/reedit"
micamedit:version="1" micamedit:offset="-1" micamedit:len="<size of the edit item>"
```

`len` equals the `edit` item length exactly (1237599 and 1368266 bytes). `offset=-1` is read here as "stored as a HEIF item, not a file tail" **[inferred]**. The four plain shots have no `micamedit` block and no `edit` item. All six also carry `MiCamera:XMPMeta` with a `<madrid_image type="701" ... width="3072" height="4096" ...>` element (watermark geometry).

The editor contains these strings **[code]**: the `.../camera/reedit` namespace, `MiCamEdit`, `XMDD`, `madrid_image`, `userConfig.json`.

### The `edit` item

A protobuf: outer field 3 holds the whole message, which contains:

- field 1: the **original, unedited image as a complete HEIC** (1.2-1.4 MB), so the editor can re-edit from the source.
- field 2: one operation (402 bytes): name `filter`, version `1.0`, a filter message, and field 11 = `micamera` (source).
  - filter fields: 1 = `58` (filter id), 2 = `100` (progress), 3 = `"513"` (a 3-char string, probably the render type, not confirmed), 4 = the colour parameter string, 5 = `APPLY_FILTER` (function).
  - no LUT bytes and no token in these two samples.

The colour parameter string, identical in both Palette shots:

```
@CubeLutEffect;cube_strength=1.0;lut_type=0;
@CvEffect;SmoothStartValue=1.4;Falloff=1.0;SmoothEndValue=0.2;DarkStrength=1.0;NoiseStrength=0.4;
@@StyleAdjustEffect;Algos=12;SharpenIntensity=0.0;ContrastIntensity=-0.44;SaturationIntensity=-0.4;Temperature=0.0;Tint=0.0;Grain=0.0;VignetteIntensity=0.0
@BlackMistEffect;LumThresh=0.5;Raduis=4.0;MixRatio=0.3
```

This is exactly the string `b00/g$a.b` parses for `@StyleAdjustEffect` (section 6). The Palette values are the `StyleAdjustEffect` fields; the other effects ride along in the same string.

### Why the earlier samples showed nothing

Copies that went through a chat app or an iOS device lose all of this: a JPEG re-encode kept only JFIF + ICC, and an iOS-saved HEIC kept an Apple MakerNote and a Xiaomi ICC profile but no `edit` item, no `micamedit` XMP and no Make/Model. Re-edit data survives only in the untouched camera original.

## 6. Palette in the Media Editor

**[code]** The pad (Saturation and Tone, plus temperature, tint, grain, sharpen, vignette) is `vz/c0` (portrait) and `vz/l0` (landscape), hosted by `vz/s` (module `/filter/provider`). It edits `b00/g` (`FilterStyleParams`), applied as an `@StyleAdjustEffect;Algos=..;SharpenIntensity=..;ContrastIntensity=..;SaturationIntensity=..;Temperature=..;Tint=..;Grain=..;VignetteIntensity=..` script.

The data comes **from the photo**, not from a device flag. Chain in the editor:

- `o5/a` reads the image metadata (`MiCameraProp`), `sl/b$a.a` extracts the re-edit data, `tl/b` decodes it (`ReEditDataBeanMsg`: images plus op list), and `ul/c$a.a` maps each `BizOpBeanMsg` by name (`portrait_refocus`, `mark`, `live`, `crop`, `watermark`, `aigc_mark`, `filter`, `adjust`).
- The `filter` op (`BizFilterBeanMsg`) holds `filterId`, `progress`, `renderType`, `colorParam`, `filterFunc`, `lutData`, `token`, `miCamStyle`. Section 5 shows the first five (and the source `micamera`) populated in real files.
- `vz/d0.buildCameraStyleOperation` turns it into a `CameraStyleFilterItem` (`b00/b`; source `micamera`). `b00/g$a.b` parses `colorParam` for the `@StyleAdjustEffect` values. The item type is a constant `LUT`; the filter pipeline accepts `LUT` or `ADJUSTABLE`.
- `vz/r.onCreate` scans the operation history for a `/filter/provider` op whose item is a `CameraStyleFilterItem`, logs `found camera style!`, and loads the filter list and the Palette flow.

I found **no device-name check** in this path. **[inferred]** Palette appears when (a) the photo still carries the camera's `edit` item with the `filter` op (and the `micamedit` XMP marker) and (b) the editor build contains this code. Both are needed.

### Implication for the camera mod

The Palette data is written by the **camera**, at capture. So on another phone the question splits in two:

1. Does that phone's camera write the `edit` item and the `micamedit` XMP when Palette is used? (Camera side; this repo's Palette hook is where to check.)
2. Does the phone's Media Editor contain the pad code? (Editor side; the 18 Pro build does.)

### Suggested tests

1. On a 17 Ultra with Palette enabled, shoot with Palette applied and copy the **original** off the phone. Run a HEIC item dump: if there is no `edit` item and no `micamedit` XMP, the camera is not writing re-edit data and the editor cannot show the pad regardless of its version.
2. If the `edit` item is present, open the file in the 18 Pro Media Editor build and in the stock editor. If the pad appears only in the newer build, the missing piece is the editor code.
3. On a device, `logcat -s PhotoFilterViewModel` shows `found camera style! name=` when the pad path is taken.

## 7. Not found yet

- The V2 MakerNote `Moment*` byte layout and which camera code writes it (needs an M10R/M9/M3 original).
- The exact request fields of `CreateLegendV2TaskParams` and what the server validates.
- Whether any remote config gates the Palette pad. None was seen in the classes read.
- The meaning of filter field 3 (`"513"`), of the `XMDD`/`XMDB` items and of the `XMI Camera`/`XMTH` segments (opaque or compressed).
- The meaning of the boolean returned by `rv/r.v` (it returns true for `TELEPHOTO_CLOUD`).
- Whether the shipped CI APK is stock or patched; it was not diffed against a stock build.
