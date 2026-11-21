# Official M10R photo: how the metadata is written

Parsed from two original JPEGs taken in M10R mode on a Xiaomi 18 Pro (2026-11-21): one at 35mm (11.7 MB) and one at 75mm (13.5 MB). Everything below was read from the files (byte-exact where a hex dump is shown). What the numbers mean is partly inferred and is marked **[inferred]**. Photos pasted into a chat lose all of this; only the original files carry it.

## 1. File layout (75mm file, byte offsets)

| Part | Where | Content |
|---|---|---|
| Primary JPEG | 0 to about 4.37 MB | 3072x4552 (the picture 3072x4096 plus the baked-in watermark band), upright, EXIF orientation 1. Carries all the metadata segments below. |
| Gain map | 4379964, 620350 bytes | JPEG 1536x2276, the Ultra HDR gain map (MPF entry 2). |
| "Raw" image | 5000314, 3964404 bytes | A second complete JPEG 3072x4096: the picture before the watermark band, with its own EXIF (15.5 KB), thumbnails and gain map. |
| Depth blob | 8964718 to end of file, 4558100 bytes | Starts with the 16 bytes `MCBOKEHSOT` + 6 zero bytes, then 4.5 MB of data with entropy 8.00 (encrypted or compressed, format unknown). |

The XMP says where the last two are, counted back from the end of the file: `rawoffset` = `rawlength` + `depthlength`, `depthoffset` = `depthlength`. Checked on both files (35mm: raw at 4801107, 4525275 bytes, depth 2354884 bytes).

## 2. Segments in the primary JPEG, in order

APP1 EXIF (13 KB) | APP3 `ALGO_COMMON\0\1\1` (3.5 KB, opaque) | APP2 ICC profile | APP5 `CLOUD_WATER\0\1\0\0\1` + zip holding `userConfig.json` (watermark settings: watermark_id, font_scale, frame_background, time/model/exif switches, ...) | APP1 XMP (63 KB) | APP4 `XIAOMI_CUSTOMIZE\0\1\1` + JSON | APP5 `XMI Camera Data\0` (zlib, 3A/AE debug metadata of the capture, 432 KB unpacked, starts "QTI Debug Metadata", "MiDebug_Version V4.6.13-...") | APP2 `XMTH` x8 (embedded preview JPEG 1080x1600 with its own EXIF, split over several segments) | APP2 `XMDD` x11 (compressed debug block) | APP3 `XMDBG_3A`, `XMDBG_HAL`, `OISINFO` (debug) | APP2 `urn:iso:std:iso:ts:21496:-1` (gain map metadata) | APP2 MPF | image data.

## 3. EXIF (big endian, MakerNote and Xiaomi tags)

Xiaomi's own tags sit in both IFD0 and the Exif IFD. Values from the 75mm file:

| Tag | Type | Value |
|---|---|---|
| 0x9999 (IFD0 and Exif) | ASCII JSON | `{"mirror":false,"sensorType":"rear","Hdr":"off","OpMode":36864,"smallPicture":false,"AIScene":0,"filterId":66048,"zoomMultiple":3.200000047683716}` (35mm file: `zoomMultiple` 1.5) |
| 0x889e (Exif) | ASCII JSON | `{"buildDevice":"hongkong","customize":"","cvLensName":"<lens effect name, UTF-8>","deviceType":1,"filterName":"<name>","livephotoInfo":"","series":"","variant":"","version":4,"waterLogo":"XIAOMI","waterName":"18 Pro"}`; `cvLensName` is empty in the 35mm file |
| 0x889d | ASCII | `Madrid` |
| 0x889a | BYTE | 0 |
| 0x88a3 | ASCII | `{}` |
| 0x8895 | SHORT | 0 |
| **0x8898** (Exif) | SHORT | **4** (also `"8898":"4"` in the customize JSON). No 0x88b0 `legendmode` tag in these files. |
| 0x8889 | ASCII | `portrait` |
| 0xa661 | ASCII | `256` |
| 0xa217 | SHORT | 1 |
| 0x9a00 | ASCII | the model name (`Xiaomi 18 Pro`) |
| 0x88a2 (IFD0, 75mm file only) | ASCII | `size:1  value:[1484.0001,1411.4865,1940.0001,1870.5889] ` (a subject box) **[inferred]** |
| Model (0x0110) | ASCII | `Xiaomi 18 Pro` (no suffix); Make `Xiaomi` |

Standard tags worth noting: Orientation 1, FNumber 1.67 (35mm) / 2.4 (75mm) (the real lens), FocalLength35 35 / 75, LightSource 21, GPS ProcessingMethod `network`.

### MakerNote (tag 0x927c in the Exif IFD), 60 bytes, identical in both files

```
58 69 61 6f 6d 69 00 01   "Xiaomi" 00 01
4d 4d                     big endian
00 04                     4 entries
00 30 00 04 00 00 00 01 00 02 00 00    tag 0x30  LONG x1  value bytes 00 02 00 00
00 31 00 04 00 00 00 01 00 00 00 00    tag 0x31  LONG x1  0
00 32 00 04 00 00 00 01 00 00 00 03    tag 0x32  LONG x1  3
00 33 00 04 00 00 00 01 00 00 00 00    tag 0x33  LONG x1  0
```

**[inferred]** by the repo's Media Editor study (`docs/media-editor-findings.md`): 0x30 = `MomentVersion` (2), 0x31 = `MomentType` (0), **0x32 = `MomentSubMode` (3 = M10R)**, 0x33 = `MomentPro` (0). The Editor needs version >= 2 and sub mode 3 to treat a photo as M10R. Note that version 2 is stored in the first half of the 4-byte value (`00 02 00 00`), not as the number 2 in the usual big-endian position; copy the bytes exactly.

## 4. XIAOMI_CUSTOMIZE (APP4)

Header `XIAOMI_CUSTOMIZE` + `00 01 01`, then a JSON object whose keys are EXIF tag ids in hex: `8898`:"4", `8895`:"0", `10f`:"Xiaomi", `88a3`:"{}", (`88a2` in the 75mm file), `version`:"32", `110`: model name, `889d`:"Madrid", `889a`:"0", `9a00`: model name, `9aaa`:"[B@<hash>" (a Java byte array printed with toString), `889e`, `9999` (the same JSON strings as in EXIF), `8889`:"portrait", `a661`:"256".

## 5. XMP (63 KB)

- `MiCamera:XMPMeta` holds two XML fragments as one escaped string: `<madrid_image type="701" ... width="3072" height="4096" .../>` and `<depthmap version="4" focuspoint="x,y" blurlevel="n" depthsize="4096,3072" rawlength rawoffset depthlength depthoffset depthOrientation="90" productName lensMode aperturesList ...>`.
  - 35mm file: `lensMode="7"`, `blurlevel="9"`, apertures `[2.0 ... 16]`.
  - 75mm file: `lensMode="3"`, `blurlevel="12"`, apertures `[1.4, 2.0 ... 16]`.
  - These two lens-mode numbers are the same ones the stock lens-effect component uses ("7" = 35mm, "3" = 75mm).
- `MiContainer` Directory: one item `Primary`, Mime `info`, `SHA_Start="SOS"`, `SHA_length` (length of the primary image data from the scan header) and `SHA` (64 hex characters, **[inferred]** SHA-256 of that data; not verified here). It is a checksum of the picture, so editing the pixels without updating it may make the Gallery treat the file as changed.
- Google Container (Ultra HDR): `Primary` and `GainMap` (`Item:Length`) plus `hdrgm:Version`.
- `MiCamBokeh:capsInfo` (37 KB), `capsStream` (22 KB), `configStream` (0.6 KB, contains the original file name and sizes), `configRequest` (240 bytes) and an empty `configResult`: base64 of binary structs that start with the bytes `5a 5a 00 00` ("ZZ"). They describe the bokeh engine's capabilities and the render request.

## 6. What this means for our app

1. **M10R identity.** An official M10R photo has the V2 MakerNote (sub mode 3) and `0x8898 = 4`, and has no `0x88b0 legendmode`. Our writer currently labels M10R as M9 (`legendmode` 1 plus the customize segment), which the Editor reads as M9 (untested).
2. **Matching the tags is cheap.** The MakerNote is 60 fixed bytes, the other tags are short strings or numbers.
3. **Adjustable depth of field cannot be copied.** The Gallery's depth-of-field editing works from the `raw` image plus the `MCBOKEHSOT` depth blob and the `MiCamBokeh` structs. The depth blob is encrypted or compressed in a format we do not know, so a person-mask blur cannot be made re-editable this way.
4. **Open questions.** What `0x8898` means (4 here; our M3 files use `0x88b0` = 2), whether `SHA` is checked, what `OpMode` 36864 versus 36866 changes, and whether the Gallery or Editor accepts a file that has the tags but no depth blob.
