# M10R tuning guide

Measured from three official M10R-mode photos of a Xiaomi 18 Pro (indoor shop scenes, ISO 50-80: a 35mm wide shot, a 35mm landscape shot and a 75mm portrait) and compared with two M10R photos taken with this app (sunlit street scenes). Numbers are 8-bit values of the picture area without the white caption bar. The official samples are few and show different scenes from ours, so every number below is a target to steer towards, not a proof; only the values marked "scene independent" do not depend on what was photographed.

## What the official look does

| Property | Official M10R (3 samples) | Ours at defaults (2 street shots) | Reading |
|---|---|---|---|
| Grey balance of mid tones (R,G,B at luma 80-150) | 120/124/122, 117/119/116 (neutral, a hair green) | 118/113/100, 124/121/102 (warm, R-B +18 to +22) | Official is neutral. Our shots are warm; part of it is sunlight, but warmth 0.3 adds to it. |
| Highlights (luma > 190) | 200/208/204, 200/208/205 (R-B -3, a hair cool) | 219/206/185, 215/208/194 (R-B +21 to +34) | Official whites stay white. |
| Black point (darkest 1 %) | 2-3 | 7-14 | Official blacks are real black. Ours are lifted by 5-10 levels. |
| White point (99th / 99.5th percentile) | 230-235 / 242-250, 0-0.5 % pixels at 250+ | 219-221 / 226 | Official never touches 255: soft shoulder, whites about 240-245. |
| Median luma | 120-127 (mean 108-113) | 54-74 (mean 82-86) | Official puts mid grey at about 120. Ours is darker, partly because the scenes are harsh sun. |
| Mid-tone saturation (HSV) in neutral scenes | 0.11-0.125 | 0.17-0.18 | Muted base, but strong colours survive (red signs and berries stay vivid, blue screens reach chroma 139). So muted, not desaturated. |
| Flat-area noise (8 px blocks in mid tones, 5th percentile of the standard deviation) | 0.7-0.9 levels (scene independent) | 2.0-2.7 levels | Official shows no visible grain at base ISO. Our grain 0.3 adds about 3.5 levels of noise. |
| Vignette (outer 10 % of the frame vs centre, luma) | 0.86-0.87 (corners 12-25 % darker) | 0.56-0.59 (scene dependent) | Subtle, roughly our 0.3-0.4 (corners x0.88 at 0.3, x0.84 at 0.4). |

## Suggested starting values (Settings > Photo > M10R look, or persist.em.m10r.*)

| Setting | Try | Why |
|---|---|---|
| Grain | 0.1 (range 0.05-0.15) | The measured noise says 0.3 is about four times too strong for ISO 50-80 shots. Raise it only for high-ISO photos. |
| Colour saturation | 0.9 | Muted but not flat. Below 0.85 the strong colours stop looking like the samples. |
| Warmth | 0.1 (0 if still orange) | Official mid tones and whites are neutral. |
| White balance (awb) | 0.8, raise towards 1.0 if the cast stays | Official is neutral; check with the grey card test below. |
| Vignette | 0.3-0.4 | Matches the measured corner falloff. |
| Detail softening | 0.3-0.4, radius 1 | Keep as now; judge at 100 % on text and foliage. |
| Lux / density | about 140 / -1.0 | Brings the median towards 110-120. In harsh sun the median stays lower than in the shop samples, that is normal. |
| Extra LUT pass | A/B test | It moves colour towards the muted original filter; keep it only if it brings the look closer. |

## Grey card test (10 minutes)
1. Photograph a white wall or sheet of paper in even light, filling the frame, in M10R mode.
2. Read the average RGB of the middle of the picture. Target: R, G and B within about 4 of each other (the official mid grey leans a hair green, +3 on G is fine).
3. If R is higher than B by more than 6, lower warmth by 0.1 and raise awb by 0.1 and repeat.

## What the sliders cannot do yet
- **Black point:** the official blacks reach 2-3; ours stop at 7-14 and no slider lowers them. A black level control (out = (in - 6) / (255 - 6)) and a highlight ceiling at about 242 would close most of the remaining tonal gap. Not built yet.
- **Sharpness:** the samples cannot be compared with ours because the scenes differ (edge energy depends on the subject). Compare the same scene in both modes if you can.
