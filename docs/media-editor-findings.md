# Media Editor findings: Legend M10R (cloud) and Palette re-edit

Static analysis of two Media Editor builds of `com.miui.mediaeditor`: 2.10.40.7 (versionCode 210994070, from the 18 Pro) and 2.10.43.0.6 (versionCode 210994306, from the 17 Ultra), the 17 Ultra Camera 6.7.000500.0 APK, and a direct parse of 18 Pro and 17 Ultra HEIC originals (shot 2026-11-21). Nothing was run on a device. Class names are obfuscated and differ per build; the doc gives both where they were checked.

Each claim is marked **[code]** (read in the dex), **[file]** (read from sample files) or **[inferred]**. Section 8 lists what is still unknown. See also [m10r-port-analysis.md](m10r-port-analysis.md) for the camera-side port.

## 1. How the editor decides a photo is a Legend photo

The resolver is `lv/t0` (`LegendaryVersionResolver`) in the 18 Pro build. It returns a `LegendaryModeInfo(version, type, ...)`. The type enum is `legendary/e`:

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
- Where the camera writes the MakerNote `Moment*` keys (and their binary layout) is not traced yet. None of the sample files is a Legend shot, so none carries a MakerNote; an M10R original is needed.

## 5. Container format of an 18 Pro HEIC original **[file]**

Parsed from six originals (3072x4552 including a baked watermark band; 4096 + 456 px). All use the same layout.

`ftyp` brands: `heic`, `mif1`, `heic`.

HEIF items (ids start at 10000):

| Item | Count | Content |
| ---- | ----- | ------- |
| `hvc1` | 54 | image tiles |
| `grid` | 1 | the primary image (grid of the tiles) |
| `Exif` | 1 | 0.7-1.2 MB. Not plain Exif: a JPEG-style segment stream (below) |
| `edit` | 0 or 1 | **only present on photos with re-edit data.** 1.2-1.4 MB |
| `XMDD` | 1 | zlib-compressed (`78 da`), 0.3-0.4 MB |
| `XMDB` | 1 | opaque, high entropy, 0.1-0.2 MB |
| `mime` | 1 | XMP (`application/rdf+xml`) |
| `User` | 1 | a zip with `userConfig.json` (watermark settings) |

The `Exif` item holds, in order: APP1 `Exif` (about 12-16 KB), APP2 ICC, APP5 `XMI Camera` (opaque), optional APP4 `QTI Debug`, then a long APP2 chain tagged `XMTH` (0.6-1.2 MB, opaque).

Private Exif tags seen on the 18 Pro files:

- `0x9999`: JSON `{mirror, sensorType, Hdr, OpMode (36866), smallPicture, AIScene, filterId, zoomMultiple}`. `filterId` is 66048 on the plain shots and 655447 on the two Palette shots.
- `0x889e`: JSON `{buildDevice ("hongkong"), deviceType, filterName, version (4), waterLogo, waterName ("18 Pro"), ...}`. `filterName` is stored with literal `?` replacing non-ASCII characters, so the style name cannot be read.
- `0x889d` = `Madrid` (theme); `0xA661` = `163`.
- No `0x927C` MakerNote and no `0x88B0` (`legendmode`): these are ordinary Photo shots, not Legend.

### XMP marker for re-edit data

The two files with re-edit data have an extra XMP block:

```
xmlns:micamedit="http://ns.xiaomi.com/photos/1.0/camera/reedit"
micamedit:version="1" micamedit:offset="-1" micamedit:len="<size of the edit item>"
```

`len` equals the `edit` item length exactly. `offset=-1` is read here as "stored as a HEIF item" **[inferred]**. The four files without re-edit data have no `micamedit` block and no `edit` item. All six carry `MiCamera:XMPMeta` with a `<madrid_image type="701" ...>` element (watermark geometry).

### The `edit` item

A protobuf: outer field 3 holds the message, which contains:

- field 1: the **original, unedited image as a complete HEIC** (1.2-1.4 MB), so the editor can re-edit from the source.
- field 2: one `BizOpBean` operation (402 bytes).

Field numbers confirmed from the generated classes in the editor **[code]**:

| Message | Fields |
| ------- | ------ |
| `BizOpBean` | 1 name, 2 version, 3 filter, 4 crop, 5 portraitRefocus, 6 adjust, 7 watermark, 8 markList, 9 live, 10 aigcMark, 11 from |
| `FilterBean` | 1 filterId, 2 progress, 3 renderType, 4 colorParam, 5 filterFunc, 6 lutData, 7 token, **8 miCamStyle** |

In the two samples: name `filter`, version `1.0`, filterId 58, progress 100, renderType `"513"`, filterFunc `APPLY_FILTER`, from `micamera`. There is **no field 8 (`miCamStyle`)**, no lutData and no token. The colour parameter string (field 4) is identical in both:

```
@CubeLutEffect;cube_strength=1.0;lut_type=0;
@CvEffect;SmoothStartValue=1.4;Falloff=1.0;SmoothEndValue=0.2;DarkStrength=1.0;NoiseStrength=0.4;
@@StyleAdjustEffect;Algos=12;SharpenIntensity=0.0;ContrastIntensity=-0.44;SaturationIntensity=-0.4;Temperature=0.0;Tint=0.0;Grain=0.0;VignetteIntensity=0.0
@BlackMistEffect;LumThresh=0.5;Raduis=4.0;MixRatio=0.3
```

### Why copies of the files showed nothing

Copies that went through a chat app or an iOS device lose all of this: a JPEG re-encode kept only JFIF + ICC, and an iOS-saved HEIC kept an Apple MakerNote and a Xiaomi ICC profile but no `edit` item and no `micamedit` XMP. Re-edit data survives only in the untouched camera original.

## 6. How the editor reads the filter operation and opens the Palette pad

**[code]** Same logic in both editor builds (names: 18 Pro build first, 17 Ultra build second).

Reading: `o5/a` reads the image metadata, `sl/b$a.a` extracts the re-edit data, `tl/b` decodes it (`ReEditDataBeanMsg`), and `ul/c$a.a` maps each `BizOpBean` by name (`portrait_refocus`, `mark`, `live`, `crop`, `watermark`, `aigc_mark`, `filter`, `adjust`).

Converting the `filter` op into editor state (`vz/d0$d.b` / `tz/d0$d.b`), two paths:

1. **Camera-style path**: when `miCamStyle` (field 8) is non-empty, `buildCameraStyleOperation` builds a `CameraStyleFilterItem` (`b00/b` / `zz/b`, source `micamera`). It takes LUT bytes from the op if present, else the local filter database, else a cloud download, and logs `source lut not found` on failure.
2. **Plain-filter path**: otherwise it looks the filter up by `filterId`, builds a normal filter item, and parses the colour string with `b00/g$a.b`, which turns the `@StyleAdjustEffect` fields into `FilterStyleParams` (tone, saturation, temperature, tint, grain, sharpen, vignette).

The 18 Pro Palette samples take **path 2** (no `miCamStyle`). That is why an editor can show "which filter was used" for them.

`vz/r.onCreate` (`tz/u.onCreate`) logs `found camera style! name=` only for path 1.

### The pad and its device gate

The pad is `micamx.compat.ui.view.ColorCardView` inside `vz/c0` (portrait) and `vz/l0` (landscape), under `vz/s`. It is visible when the view model is in state `StateParamAdjust` (enum `b00/i`: `StateSelected`, `StateUnselected`, `StateParamAdjust`; `i00/d.j0()` tests it). Tapping an already-selected filter item requests that state through `i00/d.d0(state)` (17 Ultra build: `g00/d.d0`).

`d0` starts with this guard **[code]**:

```
if (state == StateParamAdjust && !md.b.b(gt.a.d)) return;   // no-op
```

`md.b.b(String[])` is true only when `Build.DEVICE` equals (ignoring case) any element of the array (false if `Build.DEVICE` is empty). `gt.a.d` is, in **both** editor builds:

```
["madrid", "venice", "hongkong"]
```

(strings are obfuscated, XOR-decoded per char with a per-build constant: -636110852 in 2.10.40.7, 814857304 in 2.10.43.0.6). `hongkong` is the `buildDevice` in the 18 Pro sample files; `madrid` is the 18 Pro Max codename in this repo's README. The 17 Ultra codename is `nezha`, which is **not** in the list.

`gt.a.d` is also read at three more sites, all the same `md.b.b` check: the filter-item select handlers (`e00/g.s`, `f00/q.s`; 17 Ultra build `c00/g.s`, `d00/v.s`) and a list-building coroutine (`k00/m2$a$a.a`; 17 Ultra build `i00/g2$a$a.a`). So one allowlist covers the whole Palette UI. The other arrays in `gt.a` (`a` 36 names, `b` 2, `c` 4) belong to a different feature check (`ch0/f.a`; 17 Ultra build `gt/b.h`).

**Conclusion for the 17 Ultra editor [code, not run]:** the code is present and identical; the pad stays off because `nezha` is not in `gt.a.d`. This matches the observation that the 17 Ultra editor shows the filter name on 18 Pro shots but no pad.

### Hook options (untested)

- Make `md.b.b` return true when called with `gt.a.d`, or write `nezha` into the `gt.a.d` array at runtime (arrays are mutable even though the field is `static final`). Class and method names are build-specific, so a module should find them by structure (a static `(String[])Z` that compares `Build.DEVICE` with `equalsIgnoreCase`, and the `gt.a` class holding four `String[]` fields), not by name.
- Spoofing `Build.DEVICE` for the editor process also passes the gate but changes every other device check in the editor.

## 7. What the 17 Ultra camera writes **[file] [code]**

Three 17 Ultra originals (stock, plain filter, filter + Palette; each 3072x4096 HEIC) have **no** `edit`, `XMDD`, `XMDB`, `mime` (XMP) or `User` items. The only custom item is `Exif`, with segments APP1, ICC, an `XMTH` chain and APP3 `OISINFO`.

- Camera JSON `0x889e`: `buildDevice "nezha"`, `customize "P1_Leica"`, `waterName "17 Ultra by Leica"`.
- `filterName`/`filterId` (`0x9999`): stock "Standard"/66048; plain filter "Chrome"/655608; filter + Palette also "Chrome"/655608.
- The Palette file differs from the plain-filter file only in timestamps and sub-second fields. No `Saturation`, `Temperature`, `StyleAdjust` or `colorParam` string exists anywhere in the file.

So the 17 Ultra camera records the filter name but **not the Palette values**, and writes **no re-edit data**. The Palette look is only in the pixels.

Camera 6.7.000500.0 **[code]**: it contains the XMP re-edit namespace code (`http://ns.xiaomi.com/photos/1.0/camera/reedit`, `reEditDecoderPlugin`, `reEditProp`, `MiCamEdit`) and builds `@StyleAdjustEffect;Algos=...` strings for rendering (`cv/s$a.a`, `MIVIRenderTag$TagForCandy.getPictureStyleCandyParams`), but has no `com.miui.camerainfra.reedit` classes (no `BizOpBean`, `ReEditData`, `colorParam`, `APPLY_FILTER`, `XMDD`, `XMDB`, `XMI Camera`). The protobuf re-edit writer seen on the 18 Pro is not in this camera build.

## 8. Implications and what is still unknown

For Palette on a phone that is not in the allowlist, two things are needed:

1. **Editor**: lift the `gt.a.d` device gate (section 6). Without the gate the editor can open the pad for any photo whose `filter` op carries a `@StyleAdjustEffect` colour string and a filter it can resolve.
2. **Photo data**: the photo must carry the `edit` item and the `micamedit` XMP marker. An 18 Pro shot (original file) already does, so the editor change alone makes the pad appear on those. A 17 Ultra shot does not, so something must write the item: a camera-side writer for the protobuf (format in section 5), including the **unfiltered source image** inside field 1. Whether the 17 Ultra pipeline can hand over the unfiltered image is not known.

### Suggested tests

1. Hook or patch the gate on the 17 Ultra editor, then open an **original** 18 Pro Palette shot (copy by cable or file manager, not through a chat app or an iPhone). `logcat -s PhotoFilterViewModel` helps.
2. Check that tapping the already-selected filter opens the pad and that the values match `SaturationIntensity` / `ContrastIntensity` in the colour string.

### Not found yet

- The V2 MakerNote `Moment*` byte layout and which camera code writes it (needs an M10R/M9/M3 original).
- The exact request fields of `CreateLegendV2TaskParams` and what the server validates.
- The meaning of the `XMDD`/`XMDB` items and of the `XMI Camera`/`XMTH` segments, and the meaning of renderType `"513"`.
- How UI values map to `ContrastIntensity`/`SaturationIntensity` (the screenshot showed Saturation -23, Tone +10; the sample strings hold -0.4 and -0.44, from a shot whose UI values were not recorded).
- The meaning of the boolean returned by `rv/r.v` (true for `TELEPHOTO_CLOUD`).
- Whether the shipped 18 Pro CI APK is stock or patched; it was not diffed against a stock build.
