# Translation review: Chinese text in the port

Please check the English column. Rows are grouped by where the text lives. "Reachable" says whether the current stripped build can show it.

## A. Text in the port's own code (199 strings)

| # | Class | Reachable now | Chinese | English |
|---|---|---|---|---|
| 1 | AiCompositionController | unreachable now (patch 50) |    ·   扫描完成，方向已锁定 |    ·   Scan complete, direction locked |
| 2 | AiCompositionController | unreachable now (patch 50) | AI 单次构图已开启，点击关闭 | AI single-shot composition on, tap to turn off |
| 3 | AiCompositionController | unreachable now (patch 50) | AI 智能构图，点击开启，长按连续拍摄 | AI composition: tap to turn on, long-press for continuous shooting |
| 4 | AiCompositionController | unreachable now (patch 50) | AI 连续构图已开启，点击关闭 | AI continuous composition on, tap to turn off |
| 5 | AiCompositionController | unreachable now (patch 50) | AI识别中 | AI analyzing |
| 6 | AiCompositionController | unreachable now (patch 50) | 保持重合，准备拍摄 | Hold the alignment, ready to shoot |
| 7 | AiCompositionController | unreachable now (patch 50) | 推荐  | Suggested  |
| 8 | AiCompositionController | unreachable now (patch 50) | 推荐方向在画面外 | Suggested direction is outside the frame |
| 9 | AiCompositionController | unreachable now (patch 50) | 无法读取手机方向，自动构图未开启 | Cannot read the phone orientation, auto composition is off |
| 10 | AiCompositionController | unreachable now (patch 50) | 横竖构图已改变，请重新开启 AI 识别 | Landscape/portrait changed, please turn AI analysis on again |
| 11 | AiCompositionController | unreachable now (patch 50) | 正在更新构图 | Updating composition |
| 12 | AiCompositionController | unreachable now (patch 50) | 没有获得可用画面 | No usable frame received |
| 13 | AiCompositionController | unreachable now (patch 50) | 点击关闭 AI 后重新开启扫描 | Tap to turn AI off, then on again to rescan |
| 14 | AiCompositionController | unreachable now (patch 50) | 相机尚未准备好，请稍后开启构图 | Camera is not ready, try composition again shortly |
| 15 | AiCompositionController | unreachable now (patch 50) | 相机状态变化，已暂停自动拍摄 | Camera state changed, auto shooting paused |
| 16 | AiCompositionController | unreachable now (patch 50) | 让圆点与圆环重合 | Line up the dot with the ring |
| 17 | AiCompositionController | unreachable now (patch 50) | 跟随箭头转动手机，目标位置已锁定 | Turn the phone with the arrow, target position locked |
| 18 | AiCompositionController | unreachable now (patch 50) | 转动手机扫描 1 秒，随后跟随箭头对准 | Sweep the phone for 1 second, then follow the arrow to aim |
| 19 | AiCompositionController | unreachable now (patch 50) | 镜头正在平滑放大 | Lens is zooming in smoothly |
| 20 | BackgroundCapture | unreachable now (full-M9 background pipeline) | 保存入口有本张 M9 选择但缺快门预约，尝试可靠补交接 | The save entry has this shot's M9 choice but no shutter reservation, trying a reliable late handoff |
| 21 | BackgroundCapture | unreachable now (full-M9 background pipeline) | 后台成片恢复失败，长按右下角影调查看原因 | Background processing recovery failed, long-press the tone button at the bottom right to see why |
| 22 | BackgroundCapture | unreachable now (full-M9 background pipeline) | 完整原图交接失败，保留原保存路径 | Full original handoff failed, keeping the original save path |
| 23 | BackgroundCapture | unreachable now (full-M9 background pipeline) | 完整原图已可靠交给后台  | Full original reliably handed to the background  |
| 24 | BackgroundCapture | unreachable now (full-M9 background pipeline) | 快门任务已预约 | Shutter job reserved |
| 25 | BackgroundCapture | unreachable now (full-M9 background pipeline) | 快门时后台服务启动失败，保留原保存路径 | Background service failed to start at shutter, keeping the original save path |
| 26 | BackgroundCapture | unreachable now (full-M9 background pipeline) | 快门预约失败，尚未接管照片 | Shutter reservation failed, photo not taken over yet |
| 27 | BackgroundCapture | unreachable now (full-M9 background pipeline) | 拍摄快照未能进入后台队列 | Capture snapshot could not enter the background queue |
| 28 | BackgroundCapture | unreachable now (full-M9 background pipeline) | 按本张拍摄时间和文件名恢复保存任务关联 | Restoring the save-job link by this shot's capture time and file name |
| 29 | BackgroundCapture | unreachable now (full-M9 background pipeline) | 未接管照片，原保存路径继续： | Photo not taken over, the original save path continues:  |
| 30 | BackgroundCapture | unreachable now (full-M9 background pipeline) | 进入相机时准备或恢复后台队列失败 | Preparing or resuming the background queue failed when entering the camera |
| 31 | BackgroundStatus | unreachable now (full-M9 background pipeline) | \nAndroid API： | \nAndroid API:  |
| 32 | BackgroundStatus | unreachable now (full-M9 background pipeline) | \n后台服务： | \nBackground service:  |
| 33 | BackgroundStatus | unreachable now (full-M9 background pipeline) | \n后台记录\n | \nBackground log\n |
| 34 | BackgroundStatus | unreachable now (full-M9 background pipeline) | \n完整记录可复制 | \nFull log can be copied |
| 35 | BackgroundStatus | unreachable now (full-M9 background pipeline) | \n最近成片\n | \nRecent photos\n |
| 36 | BackgroundStatus | unreachable now (full-M9 background pipeline) | \n最近成片错误\n | \nRecent processing errors\n |
| 37 | BackgroundStatus | unreachable now (full-M9 background pipeline) | \n通知权限： | \nNotification permission:  |
| 38 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 后台成片与通知 · P9 | Background processing and notifications · P9 |
| 39 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 后台成片诊断 | Background processing diagnostics |
| 40 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 复制诊断 | Copy diagnostics |
| 41 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 完美移植m9 · 后台修复 P9\n | M9 Full Processing · background repair P9\n |
| 42 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 已允许 | Allowed |
| 43 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 应用： | App:  |
| 44 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 待完成： | Pending:  |
| 45 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 未允许 | Not allowed |
| 46 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 未运行 | Not running |
| 47 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 运行中 | Running |
| 48 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 还没有建立拍照队列\n | No photo queue has been created yet\n |
| 49 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 通知设置 | Notification settings |
| 50 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 重试成片 | Retry processing |
| 51 | BackgroundStatus | unreachable now (full-M9 background pipeline) | 队列读取失败： | Failed to read the queue:  |
| 52 | BackgroundStatus | unreachable now (full-M9 background pipeline) | ，失败保留： | , kept after failure:  |
| 53 | CaptureTrace | unreachable now (full-M9 background pipeline) | 完美移植m9处理完成，正在保存 | M9 Full Processing finished, saving |
| 54 | CaptureTrace | unreachable now (full-M9 background pipeline) | 完美移植m9未完成： | M9 Full Processing did not finish:  |
| 55 | CaptureTrace | unreachable now (full-M9 background pipeline) | 正在生成完美移植m9，请稍候 | Running M9 Full Processing, please wait |
| 56 | CaptureTrace | unreachable now (full-M9 background pipeline) | 读取相片 | Reading the photo |
| 57 | CaptureTrace | unreachable now (full-M9 background pipeline) | （ |  ( |
| 58 | CaptureTrace | unreachable now (full-M9 background pipeline) | ） | ) |
| 59 | DiagLog | log file | 上次会话异常退出\n | The previous session exited abnormally\n |
| 60 | DiagLog | log file | 会话开始 | Session started |
| 61 | FullM9Engine | unreachable now (full-M9 background pipeline) | M9影调与色彩恢复 | M9 tone and color restoration |
| 62 | FullM9Engine | unreachable now (full-M9 background pipeline) | 完美移植m9 size= | M9 Full Processing size= |
| 63 | FullM9Engine | unreachable now (full-M9 background pipeline) | 影调与输出降噪 | Tone and output denoising |
| 64 | FullM9Engine | unreachable now (full-M9 background pipeline) | 最终HDR与JPEG编码 | Final HDR and JPEG encoding |
| 65 | FullM9Engine | unreachable now (full-M9 background pipeline) | 水印 | Watermark |
| 66 | FullM9Engine | unreachable now (full-M9 background pipeline) | 精细纹理恢复 | Fine texture restoration |
| 67 | FullM9Engine | unreachable now (full-M9 background pipeline) | 输入降噪 | Input denoising |
| 68 | FullM9Import | unreachable now (full-M9 background pipeline) | 内存不足，处理未完成 | Out of memory, processing did not finish |
| 69 | FullM9Import | unreachable now (full-M9 background pipeline) | 处理失败： | Processing failed:  |
| 70 | FullM9Import | unreachable now (full-M9 background pipeline) | 完美移植m9照片已保存 | M9 Full Processing photo saved |
| 71 | FullM9Import | unreachable now (full-M9 background pipeline) | 开始处理完美移植m9 | Starting M9 Full Processing |
| 72 | FullM9Import | unreachable now (full-M9 background pipeline) | 模型或RAW解码器无法使用 | The model or RAW decoder is unavailable |
| 73 | FullM9Ui | unreachable now (full-M9 background pipeline) | 完美移植m9 | M9 Full Processing |
| 74 | FullM9Ui | unreachable now (full-M9 background pipeline) | 完美移植m9\n小米Ultra徕卡版徕卡一瞬\n独立M9影调 · 智能降噪 · 清晰输出 | M9 Full Processing\nXiaomi Ultra Leica edition, Leica Essential\nStandalone M9 tone · smart denoising · crisp output |
| 75 | FullM9Ui | unreachable now (full-M9 background pipeline) | 完美移植m9 影调，点击切换 | M9 Full Processing tone, tap to switch |
| 76 | FullM9Ui | unreachable now (full-M9 background pipeline) | 完美移植m9 影调，点击切换，长按查看后台成片状态 | M9 Full Processing tone, tap to switch, long-press to see the background processing status |
| 77 | FullM9Ui | unreachable now (full-M9 background pipeline) | 完美移植m9_intro | (left unchanged: internal key) |
| 78 | FullM9Ui | unreachable now (full-M9 background pipeline) | 确认使用 | Confirm |
| 79 | ImageUtils | error text | 无法读取图片 | Cannot read the image |
| 80 | LegendExperimentActivity | unreachable (nothing opens it) | \n这只检查图加载；即使加载成功，也需要继续验证推理输出。 | \nThis only checks graph loading; even if it loads, the inference output still needs to be verified. |
| 81 | LegendExperimentActivity | unreachable (nothing opens it) | V85 → V81\n当前试验仍未通过 DSP 图加载，暂不能用于拍照。\n独立检查 M9 原厂模型加载结果，不会生成备用效果照片。 | V85 → V81\nThe current experiment still fails to load the graph on the DSP and cannot be used for shooting yet.\nThis independently checks whether the original M9 factory model loads and does not produce fallback-effect photos. |
| 82 | LegendExperimentActivity | unreachable (nothing opens it) | 传奇一瞬 · 原厂模型实验 | Legend Moment · factory model experiment |
| 83 | LegendExperimentActivity | unreachable (nothing opens it) | 检查本机模型兼容性 | Check model compatibility on this device |
| 84 | LegendExperimentActivity | unreachable (nothing opens it) | 模型检查失败，进程返回  | Model check failed, the process returned  |
| 85 | LegendExperimentActivity | unreachable (nothing opens it) | 模型检查失败： | Model check failed:  |
| 86 | LegendExperimentActivity | unreachable (nothing opens it) | 模型检查超时 | Model check timed out |
| 87 | LegendExperimentActivity | unreachable (nothing opens it) | 正在检查… | Checking… |
| 88 | LegendExperimentActivity | unreachable (nothing opens it) | 返回拍摄 | Back to shooting |
| 89 | LegendaryPostProcessor | toast after a failed shot | 处理已中断，本张已保留原片 | Processing was interrupted, the original photo was kept |
| 90 | LegendaryPostProcessor | toast after a failed shot | 处理队列已满，本张已保留原片 | The processing queue is full, the original photo was kept |
| 91 | LegendaryPostProcessor | toast after a failed shot | 影调处理失败，本张已保留原片 | Tone processing failed, the original photo was kept |
| 92 | LegendaryPostProcessor | toast after a failed shot | 徕卡算法处理失败，已保留原始照片 | Leica algorithm processing failed, the original photo was kept |
| 93 | LegendaryPostProcessor | toast after a failed shot | 本帧 RAW 不可用，已使用相机 JPEG 处理 | RAW is unavailable for this frame, processed from the camera JPEG instead |
| 94 | LeicaEngine | diagnostic log + style names | )，降级 M9 LUT | ), falling back to the M9 LUT |
| 95 | LeicaEngine | diagnostic log + style names | M10R styletrans 失败，CPU 补丁链接管 | M10R styletrans failed, the CPU patch chain took over |
| 96 | LeicaEngine | diagnostic log + style names | M10R 降级纯 LUT+暗角 (allowCpuFallback= | M10R fell back to plain LUT + vignette (allowCpuFallback= |
| 97 | LeicaEngine | diagnostic log + style names | M13 SepLUT 失败( | M13 SepLUT failed ( |
| 98 | LeicaEngine | diagnostic log + style names | M3 完整链不可用，降级旧链 | M3 full chain unavailable, falling back to the old chain |
| 99 | LeicaEngine | diagnostic log + style names | M4 LUT 加载失败，输出原图 | M4 LUT failed to load, outputting the original image |
| 100 | LeicaEngine | diagnostic log + style names | M9 完整链不可用，CPU 补丁链接管 | M9 full chain unavailable, the CPU patch chain took over |
| 101 | LeicaEngine | diagnostic log + style names | M9 降级纯 LUT (allowCpuFallback= | M9 fell back to plain LUT (allowCpuFallback= |
| 102 | LeicaEngine | diagnostic log + style names | M9P 完整链不可用，CPU 补丁链接管 | M9P full chain unavailable, the CPU patch chain took over |
| 103 | LeicaEngine | diagnostic log + style names | M9P 降级纯 LUT (allowCpuFallback= | M9P fell back to plain LUT (allowCpuFallback= |
| 104 | LeicaEngine | diagnostic log + style names | 冷白胶片 | Cool white film |
| 105 | LeicaEngine | diagnostic log + style names | 彩色经典 | Classic color |
| 106 | LeicaEngine | diagnostic log + style names | 彩色经典·激进版 | Classic color · bold |
| 107 | LeicaEngine | diagnostic log + style names | 暗角颗粒 | Vignette grain |
| 108 | LeicaEngine | diagnostic log + style names | 浓青橙 · 电影暗调 | Deep teal-orange · cinematic dark tone |
| 109 | LeicaEngine | diagnostic log + style names | 色彩后推失败，返回原字节 | Color push failed, returning the original bytes |
| 110 | LeicaEngine | diagnostic log + style names | 黑白经典 | Classic black and white |
| 111 | M3Mono | log |  -> 已灰度跳过 |  -> already grayscale, skipped |
| 112 | M9CpuFallback | log | logcat 不可用:  | logcat unavailable:  |
| 113 | M9Graph | unreachable now (full-M9 background pipeline) |  分块 |  tiles |
| 114 | M9Graph | unreachable now (full-M9 background pipeline) | M9风格模型完成 | M9 style model done |
| 115 | M9Graph | unreachable now (full-M9 background pipeline) | 色彩恢复  | Color restoration  |
| 116 | MarkDiagnostic | log file |  Exif段数= |  Exif segment count= |
| 117 | MarkDiagnostic | log file | EXIF序? | EXIF order? |
| 118 | MarkDiagnostic | log file | EXIF短 | EXIF too short |
| 119 | MarkDiagnostic | log file | IFD0越界 | IFD0 out of bounds |
| 120 | MarkDiagnostic | log file | 无EXIF | No EXIF |
| 121 | MomentBridge | style names/notes (carousel, Gallery) | \nAI 成片风格示意；预览按风格着色，成片运行对应完整模型。 | \nAI style illustration; the preview is tinted by style, the final photo runs the matching full model. |
| 122 | MomentBridge | style names/notes (carousel, Gallery) |  影调，点击切换 |  tone, tap to switch |
| 123 | MomentBridge | style names/notes (carousel, Gallery) | ARRI 2049 · 青橙电影 | ARRI 2049 · teal-orange cinema |
| 124 | MomentBridge | style names/notes (carousel, Gallery) | Alexa LUT → 电影着色 → 暗角颗粒 | Alexa LUT → cinematic grading → vignette and grain |
| 125 | MomentBridge | style names/notes (carousel, Gallery) | CCD · 冷白胶片 | CCD · cool white film |
| 126 | MomentBridge | style names/notes (carousel, Gallery) | M10-R LUT → 风格模型 / CPU → 暗角颗粒 | M10-R LUT → style model / CPU → vignette and grain |
| 127 | MomentBridge | style names/notes (carousel, Gallery) | M10-R · 颗粒暗角 | M10-R · grain and vignette |
| 128 | MomentBridge | style names/notes (carousel, Gallery) | M3 · 银盐黑白 | M3 · silver-halide black and white |
| 129 | MomentBridge | style names/notes (carousel, Gallery) | M3 原始滤镜 → Monopan 黑白 → 黑白成片 | M3 original filter → Monopan black and white → black-and-white photo |
| 130 | MomentBridge | style names/notes (carousel, Gallery) | M9 · 经典彩色 | M9 · classic color |
| 131 | MomentBridge | style names/notes (carousel, Gallery) | M9 模型链 → 增强 LUT → 饱和度与对比度增强 | M9 model chain → enhanced LUT → saturation and contrast boost |
| 132 | MomentBridge | style names/notes (carousel, Gallery) | M9+ · 浓郁彩色 | M9+ · rich color |
| 133 | MomentBridge | style names/notes (carousel, Gallery) | SepLUT FiveK → 肤色保护与胶片调色 → 暗角颗粒 | SepLUT FiveK → skin-tone protection and film grading → vignette and grain |
| 134 | MomentBridge | style names/notes (carousel, Gallery) | 保存入口在主线程，所选模型未执行 | The save entry is on the main thread, the selected model did not run |
| 135 | MomentBridge | style names/notes (carousel, Gallery) | 保留原 6.0 成片方式 | Keeps the original 6.0 processing |
| 136 | MomentBridge | style names/notes (carousel, Gallery) | 克制色彩、细腻颗粒与暗角 | Restrained color, fine grain and vignette |
| 137 | MomentBridge | style names/notes (carousel, Gallery) | 内存不足，导入处理未完成 | Out of memory, import processing did not finish |
| 138 | MomentBridge | style names/notes (carousel, Gallery) | 冷白色调、清透色彩 | Cool white tone, clear color |
| 139 | MomentBridge | style names/notes (carousel, Gallery) | 原 6.0 | Original 6.0 |
| 140 | MomentBridge | style names/notes (carousel, Gallery) | 原 6.0 影调 | Original 6.0 tone |
| 141 | MomentBridge | style names/notes (carousel, Gallery) | 原包兼容分支： | Original package compatibility branch:  |
| 142 | MomentBridge | style names/notes (carousel, Gallery) | 参考色彩；保留原版成片 | Reference color; keeps the original photo |
| 143 | MomentBridge | style names/notes (carousel, Gallery) | 场景分类网络 → 三组 3D LUT 融合 | Scene classification network → blend of three 3D LUTs |
| 144 | MomentBridge | style names/notes (carousel, Gallery) | 导入处理失败： | Import processing failed:  |
| 145 | MomentBridge | style names/notes (carousel, Gallery) | 尚未拍摄 | Not shot yet |
| 146 | MomentBridge | style names/notes (carousel, Gallery) | 开始处理导入照片 | Starting to process the imported photo |
| 147 | MomentBridge | style names/notes (carousel, Gallery) | 影调照片已保存 | Tone photo saved |
| 148 | MomentBridge | style names/notes (carousel, Gallery) | 按场景自然调整明暗与色彩 | Naturally adjusts brightness and color by scene |
| 149 | MomentBridge | style names/notes (carousel, Gallery) | 本张未完成所选影调，请改选模型后重拍 | This shot did not get the selected tone, choose a model again and retake |
| 150 | MomentBridge | style names/notes (carousel, Gallery) | 模型处理失败： | Model processing failed:  |
| 151 | MomentBridge | style names/notes (carousel, Gallery) | 此文件的模型或 RAW 解码器无法使用 | The model or RAW decoder is unavailable for this file |
| 152 | MomentBridge | style names/notes (carousel, Gallery) | 温润色彩、经典层次 | Warm color, classic tonal layers |
| 153 | MomentBridge | style names/notes (carousel, Gallery) | 自适应 LUT | Adaptive LUT |
| 154 | MomentBridge | style names/notes (carousel, Gallery) | 自适应 LUT · 场景自然 | Adaptive LUT · natural scenes |
| 155 | MomentBridge | style names/notes (carousel, Gallery) | 色彩更鲜明、对比更浓郁 | More vivid color, richer contrast |
| 156 | MomentBridge | style names/notes (carousel, Gallery) | 请先选择 L-Moment 影调 | Please choose an L-Moment tone first |
| 157 | MomentBridge | style names/notes (carousel, Gallery) | 青色阴影、暖橙高光 | Teal shadows, warm orange highlights |
| 158 | MomentBridge | style names/notes (carousel, Gallery) | 风格迁移 / 色彩修正 → M9 LUT | Style transfer / color correction → M9 LUT |
| 159 | MomentBridge | style names/notes (carousel, Gallery) | 黑白层次、银盐颗粒 | Black-and-white tonal layers, silver-halide grain |
| 160 | NotificationPermission | unreachable now (patch 63 stops the prompt) | 已提交通知权限请求，等待系统结果 | Notification permission requested, waiting for the system result |
| 161 | NotificationPermission | unreachable now (patch 63 stops the prompt) | 无法打开系统通知设置 | Cannot open the system notification settings |
| 162 | NotificationPermission | unreachable now (patch 63 stops the prompt) | 通知权限已允许 | Notification permission allowed |
| 163 | NotificationPermission | unreachable now (patch 63 stops the prompt) | 通知权限未允许；后台计算仍独立运行 | Notification permission not allowed; background processing still runs on its own |
| 164 | NotificationPermission | unreachable now (patch 63 stops the prompt) | 通知权限请求被系统拒绝，可从后台状态打开通知设置 | The system denied the notification permission request, notification settings can be opened from the background status |
| 165 | NotificationPermission | unreachable now (patch 63 stops the prompt) | 通知请求未收到有效结果，没有记录成已请求 | No valid result for the notification request, not recorded as requested |
| 166 | NotificationPermission | unreachable now (patch 63 stops the prompt) | 通知请求等待相机权限或窗口焦点，下次进入重试 | The notification request is waiting for camera permission or window focus, will retry next time |
| 167 | OriginalWatermark | toast | 水印添加失败，照片已保存 | Adding the watermark failed, the photo was saved |
| 168 | PhotoJobStore | unreachable now (full-M9 background pipeline) |  张： | :  |
| 169 | PhotoJobStore | unreachable now (full-M9 background pipeline) | 第  | Photo  |
| 170 | PhotoMediaPublisher | unreachable now (full-M9 background pipeline) | 写入相册 | Writing to the gallery |
| 171 | PhotoMediaPublisher | unreachable now (full-M9 background pipeline) | 发布相片 | Publishing the photo |
| 172 | PhotoMediaPublisher | unreachable now (full-M9 background pipeline) | 已保存到相册 | Saved to the gallery |
| 173 | PhotoProcessingService | unreachable now (full-M9 background pipeline) |  · 待完成  |  · pending  |
| 174 | PhotoProcessingService | unreachable now (full-M9 background pipeline) |  张 |  photos |
| 175 | PhotoProcessingService | unreachable now (full-M9 background pipeline) |  张生成或保存失败，检查点保留 |  photos failed to process or save, checkpoint kept |
| 176 | PhotoProcessingService | unreachable now (full-M9 background pipeline) |  张相片 |  photos |
| 177 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | % · 待完成  | % · pending  |
| 178 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 停止前读取队列失败，保留检查点 | Failed to read the queue before stopping, checkpoint kept |
| 179 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 可靠保存成片 | Reliable saving of finished photos |
| 180 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 后台服务初始化失败 | Background service failed to initialize |
| 181 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 后台服务就绪 | Background service ready |
| 182 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 后台服务未被系统解析，未报告成启动成功 | The system did not resolve the background service, not reported as started |
| 183 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 后台逐张生成与保存相片 | Processes and saves photos one by one in the background |
| 184 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 后台队列执行失败，检查点保留 | Background queue run failed, checkpoint kept |
| 185 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 完美移植m9 · 后台成片 | M9 Full Processing · background processing |
| 186 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 完美移植m9 · 正在生成相片 | M9 Full Processing · creating the photo |
| 187 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 已请求启动后台成片服务 | Requested to start the background processing service |
| 188 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 成片完成，已保存到相册 | Processing done, saved to the gallery |
| 189 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 本轮队列处理结束 | This queue run has finished |
| 190 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 没有活动的成片任务 | No active processing job |
| 191 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 生成失败，原图已保留；打开相机重试 | Processing failed, the original was kept; open the camera to retry |
| 192 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 相片成片进度 | Photo processing progress |
| 193 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 等待原图入队 | Waiting for the original to be queued |
| 194 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 系统拒绝启动后台成片服务 | The system refused to start the background processing service |
| 195 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 系统要求后台成片服务超时停止，检查点保留 | The system timed out the background processing service, checkpoint kept |
| 196 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 读取第  | Reading photo  |
| 197 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 部分相片未完成，打开相机重试 | Some photos were not finished, open the camera to retry |
| 198 | PhotoProcessingService | unreachable now (full-M9 background pipeline) | 阶段： | Stage:  |
| 199 | ToneBadge | badge | 自适应 | Adaptive |

## B. Text in the port's resources (default `values/strings.xml`, no English version exists)

| Name | Chinese | English |
|---|---|---|
| frv | 相机操作 | Camera operation |
| frw | 分析预览画面 | Analyzing the preview |
| fv7 | 按\"确认\"键抓284log保存现场 | Press "Confirm" to capture the 284 log and save the scene |
| fv8 | 错误码: | Error code: |
| fv9 | 相机异常 | Camera error |
| fv_ | 照片名: | Photo name: |
| fva | 请3指下滑进行屏幕截屏 | Swipe down with three fingers to take a screenshot |
| fvb | 问题时间: | Issue time: |
| fvc | 问题类型: | Issue type: |
| fvd | 海拔 | Altitude |
| g25 | 徕卡一瞬 | Essential Camera |
| h1j | 徕卡一瞬 | Essential Camera |
| gco | 响应体解析失败，可能是返回格式有问题 | Failed to parse the response body, the returned format may be wrong |
| gcp | 场景解析成功 | Scene parsed successfully |
| gei | 杜比模式色彩空间不正确，请联系研发 | Dolby mode color space is incorrect, please contact development |
| gip | 龙舌兰 | Tequila |
| giq | 清新蓝 | Fresh Blue |
| gir | 汽水 | Soda |
| gis | 南法 | South of France |
| git | 春野 | Spring Field |
| giu | 晴野 | Sunny Field |
| giv | 落日 | Sunset |
| giw | 日落金 | Sunset Gold |
| giy | 知闲 | Leisure |
| gjh | 双指捏合可进行变焦 | Pinch with two fingers to zoom |
| gmc | 相机引导动画 | Camera guide animation |
| gqv | 纬度 | Latitude |
| gua | 经度 | Longitude |
| gud | 春节 | Spring Festival |
| gue | 元宵 | Lantern Festival |
| guf | 腊八 | Laba Festival |
| gug | 龙抬头 | Dragon Head-Raising Day |
| guh | 端午节 | Dragon Boat Festival |
| gui | 七夕 | Qixi Festival |
| guj | 中元节 | Ghost Festival |
| guk | 中秋 | Mid-Autumn Festival |
| gul | 重阳 | Double Ninth Festival |
| h7n | 权限受限，请联系研发 | Permission restricted, please contact development |
| hie | 延长触摸对焦超时时间 | Extend the touch-focus timeout |
| hin | 开启视频平滑变焦功能 | Turn on smooth video zoom |
| hkk | 小米影像大模型算法-1 | Xiaomi Imaging Large Model Algorithm-1 |
| hkm | 网信算备110108340172001240033号 | Cyberspace Administration algorithm filing no. 110108340172001240033 |
| hko | 小米澎湃影像 | Xiaomi Hyper Imaging |
| hoe | 录像中定时拍照 | Timed photo during video recording |
| hoh | 录像中拍照 DUMP NDD | Photo during video recording DUMP NDD |
| hvs | 国庆节 | National Day |
| hvt | 元旦 | New Year's Day |
| hvu | 万圣夜 | Halloween |
| hvv | 警察节 | Police Day |
| hvw | 公祭日 | National Memorial Day |
| hvx | 平安夜 | Christmas Eve |
| hvy | 圣诞节 | Christmas |
| hvz | 情人节 | Valentine's Day |
| hw0 | 妇女节 | Women's Day |
| hw1 | 植树节 | Arbor Day |
| hw2 | 消费者日 | Consumer Rights Day |
| hw3 | 愚人节 | April Fools' Day |
| hw4 | 劳动节 | Labor Day |
| hw5 | 青年节 | Youth Day |
| hw6 | 护士节 | Nurses' Day |
| hw7 | 儿童节 | Children's Day |
| hw8 | 建党节 | Party Founding Day |
| hw9 | 七七事变 | Marco Polo Bridge Incident |
| hw_ | 建军节 | Army Day |
| hwa | 抗战胜利 | Victory over Japan |
| hwb | 教师节 | Teachers' Day |
| hwc | 九一八 | September 18 Incident |
| i1u | 脚架模式：%1$d分 | Tripod mode: %1$d min |
| i1v | 脚架模式：%1$d分%2$d秒 | Tripod mode: %1$d min %2$d s |
| i1w | 脚架模式：%1$d秒 | Tripod mode: %1$d s |
| i34 | 脚架模式 | Tripod mode |

Left untranslated on purpose (only used to write Chinese calendar dates, so they only appear with a Chinese-calendar watermark): the lunar day names (初一 to 三十 and 廿一 to 廿九), month and number characters, the zodiac animals and the stems and branches. Say if you want them transliterated.

## C. App and component names

| Where | Chinese | English |
|---|---|---|
| Launcher label (already done) | 徕卡一瞬 | Essential Camera |
| Six other components (settings and helper screens) | 徕卡风味版 | Essential Camera (proposed) |
| Model experiment screen | 传奇一瞬 · 原厂模型实验 | Legend Moment · factory model experiment |

## D. Not translated: the stock camera's own internals

About 2,000 more Chinese strings sit in the stock camera code: holiday and scene names, settings labels (for example 景深扩展 "Depth extension", 超级长焦 "Super telephoto", 自动夜景 "Auto night", 定时连拍 "Timed burst", 超清 "Ultra clear"), cloud-parameter descriptions and telemetry messages. Many of the odd-looking ones are not Chinese at all but encoded text. I would only translate the ones you actually see on screen: send me a screenshot or the English name of any screen that shows Chinese.

## Notes and questions

- 徕卡一瞬 is "Leica Moment" literally; the 17 Ultra's English name is "Leica Essential" and the 18 Pro's is "Essential Moment". I used "Essential Camera" for the app and "Leica Essential" where the text refers to the mode.
- 传奇一瞬 is "Legend Moment".
- 完美移植m9 is "perfect port of M9"; that whole pipeline is not reachable in this build, so those lines would never show.
- 知闲 (palette name, string giy) has no obvious English name; I wrote "Leisure". Please correct it if you know the official one.
- 小米澎湃影像 is "Xiaomi Surge/Hyper Imaging"; I used "Xiaomi Hyper Imaging" to match HyperOS. The filing number string is a legal notice and I kept the number.
