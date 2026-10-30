# Direct calls to non-public Android APIs in the 18 Pro camera (6.8.002090.2)

Static scan of the apktool smali against the public `android-36` SDK (`api-versions.xml`). Reflection is not covered (it fails with NoSuchMethodException and is mostly caught). A direct call to a hidden method fails with `NoSuchMethodError` when the instruction first runs in an app that is not allowed to use hidden APIs (system apps are). 135 distinct references, 269 call sites; the port has the same set (134 shared, 1 only in the 18 Pro build), so the port relies on hidden-API access from the phone's setup.

Kinds: CLASS-HIDDEN = class not in the public SDK; METHOD-HIDDEN = public class, hidden method; FIELD-HIDDEN/INTERNAL = hidden field or `dalvik`/`com.android.internal` class. The SDK list is API 36 and the phone runs API 37, so a few entries may be false positives.

| Sites | Class | Where (examples) |
| ---: | --- | --- |
| 94 | `android.os.HwParcel` (CLASS-HIDDEN): <init>, enforceInterface, readBuffer, readEmbeddedBuffer, readInt32, readNativeHandle | Tp/d.smali, c/a.smali, nA/a.smali, nA/b$a.smali |
| 28 | `android.media.AudioParaManger` (CLASS-HIDDEN): <init>, creatOzoEffect, createAudioEffects, createAudioObject, createOzo, getAudioConfig | H1/a.smali |
| 23 | `android.os.HwBlob` (CLASS-HIDDEN): <init>, getBool, getInt32, getInt64, getString, handle | c/a.smali, nA/a.smali, nA/c$a.smali, nA/d.smali |
| 18 | `android.os.HidlSupport` (CLASS-HIDDEN): deepEquals, deepHashCode, getPidIfSharable, interfacesEqual | c/a.smali, nA/a.smali, nA/b$a.smali, nA/c$a.smali |
| 12 | `dalvik.system.BaseDexClassLoader` (INTERNAL): <init>, findClass, findLibrary, findResource, findResources | com/iqiyi/android/qigsaw/core/splitload/SplitDelegateClassloader.smali, com/iqiyi/android/qigsaw/core/splitload/SplitDexClassLoader.smali, xcrash/a.smali |
| 8 | `android.content.res.ResourcesKey` (CLASS-HIDDEN-FIELD): mResDir, mSplitResDirs | Jf/d.smali, miuix/autodensity/g.smali |
| 7 | `android.os.IHwBinder` (CLASS-HIDDEN): linkToDeath, queryLocalInterface, transact | Tp/d.smali, nA/b$a.smali, nA/b.smali |
| 7 | `android.hardware.camera2.params.StreamConfiguration` (CLASS-HIDDEN): getFormat, getSize, isOutput | l9/g.smali |
| 6 | `android.hardware.camera2.impl.CameraMetadataNative` (CLASS-HIDDEN): <init>, getAllVendorKeys, set, setupGlobalVendorTagDescriptor | Tp/e.smali, ia/D0.smali, l9/g.smali, v6/b.smali |
| 6 | `android.app.ResourcesManager` (CLASS-HIDDEN): getInstance | Jf/c.smali, Jf/d.smali, miuix/autodensity/g.smali |
| 6 | `android.os.SystemProperties` (CLASS-HIDDEN): get, getBoolean, getInt, getLong, set | l9/g.smali, miuix/core/util/SystemProperties.smali |
| 5 | `android.app.ActivityOptions` (METHOD-HIDDEN): makeHyperViewScaleAnimation, makeMiuiClipAnimation, makeMiuiRoundAnimation, makeScaleUpAnimationFromRoundedView, makeScaleUpDown | miuix/transition/a.smali |
| 4 | `android.os.HwBinder` (CLASS-HIDDEN): <init>, enableInstrumentation, getService | Tp/d.smali, nA/b.smali, nA/c$a.smali |
| 4 | `android.hardware.camera2.CaptureRequest` (METHOD-HIDDEN): containsTarget, getLogicalCameraId, getNativeCopy, getTargets | Tp/e.smali |
| 4 | `android.os.storage.VolumeInfo` (CLASS-HIDDEN): getDisk, getPath, getType, isMountedWritable | Vp/e.smali |
| 3 | `dalvik.system.PathClassLoader` (INTERNAL): <init> | Px/a.smali, com/iqiyi/android/qigsaw/core/splitload/SplitDelegateClassloader.smali |
| 3 | `android.hardware.camera2.params.HighSpeedVideoConfiguration` (CLASS-HIDDEN): getBatchSizeMax, getFpsMax, getFpsMin | Tp/b$a.smali |
| 2 | `android.hardware.camera2.impl.CameraCaptureSessionImpl` (CLASS-HIDDEN): replaceSessionClose | Tp/a.smali, com/xiaomi/camera/mivi/qcom/MockCameraImageReceiver.smali |
| 2 | `android.hardware.camera2.CaptureRequest$Builder` (METHOD-HIDDEN): <init>, setPartOfCHSRequestList | Tp/e.smali |
| 2 | `dalvik.system.VMRuntime` (INTERNAL): clearGrowthLimit, getRuntime | Up/h.smali |
| 2 | `android.provider.MiuiSettings$SettingsCloudData` (CLASS-HIDDEN): getCloudDataList, getCloudDataString | Wp/d.smali |
| 2 | `android.os.ServiceManager` (CLASS-HIDDEN): getService | Vp/d.smali, hy/a.smali |
| 1 | `dalvik.system.DelegateLastClassLoader` (INTERNAL): <init> | com/google/android/gms/dynamite/DynamiteModule.smali |
| 1 | `dalvik.system.DexClassLoader` (INTERNAL): <init> | com/iqiyi/android/qigsaw/core/splitinstall/SplitInstallerImpl.smali |
| 1 | `android.hardware.camera2.CameraCharacteristics` (METHOD-HIDDEN): getNativeCopy | Tp/b.smali |
| 1 | `android.hardware.camera2.CaptureRequest$Key` (METHOD-HIDDEN): getNativeKey | Tp/b.smali |
| 1 | `android.hardware.camera2.impl.CameraMetadataNative$Key` (CLASS-HIDDEN): getTag | Tp/b.smali |
| 1 | `android.hardware.camera2.impl.CameraConstrainedHighSpeedCaptureSessionImpl` (CLASS-HIDDEN): replaceSessionClose | Tp/a.smali |
| 1 | `android.provider.Settings$Secure` (METHOD-HIDDEN): getStringForUser | Up/f.smali |
| 1 | `android.os.Process` (METHOD-HIDDEN): getTotalMemory | Up/e.smali |
| 1 | `android.os.UserHandle` (METHOD-HIDDEN): myUserId | Up/g.smali |
| 1 | `android.location.CountryDetector` (CLASS-HIDDEN): detectCountry | Up/b.smali |
| 1 | `android.location.Country` (CLASS-HIDDEN): getCountryIso | Up/b.smali |
| 1 | `android.os.MessageQueue` (METHOD-HIDDEN): isPolling | Up/d.smali |
| 1 | `android.os.MemoryFile` (METHOD-HIDDEN): getFileDescriptor | Up/c.smali |
| 1 | `android.content.Context` (METHOD-HIDDEN): createContextAsUser | Up/a.smali |
| 1 | `android.provider.MiuiSettings$System` (CLASS-HIDDEN): getBoolean | Wp/e.smali |
| 1 | `android.provider.MiuiSettings$Global` (CLASS-HIDDEN): getBoolean | Wp/c.smali |
| 1 | `android.os.storage.StorageManager` (METHOD-HIDDEN): getVolumes | Vp/e.smali |
| 1 | `android.os.storage.DiskInfo` (CLASS-HIDDEN): isSd | Vp/e.smali |
| 1 | `android.hardware.input.InputManager` (METHOD-HIDDEN): injectInputEvent | Vp/b.smali |
| 1 | `android.hardware.display.DisplayManager` (METHOD-HIDDEN): setTemporaryAutoBrightnessAdjustment | Vp/a.smali |
| 1 | `com.android.internal.view.menu.MenuBuilder` (INTERNAL): <init> | miuix/appcompat/internal/view/menu/d.smali |

## Seen failing on the 17 Ultra so far

- `CameraMetadataNative.setupGlobalVendorTagDescriptor` (`v6/b`, `v6/d`): removed by patch P12.
- `CameraCharacteristics.getNativeCopy` (`Tp/b`, called from `l9.g.<init>` via `v6.b.Q`): next crash, device test 7.
- Likely next in the same constructor (`l9/g`): `StreamConfiguration.isOutput/getSize/getFormat`, `SystemProperties.getBoolean`.
- Wrapper classes holding most hidden calls: `Tp/*` (camera2 internals), `Up/*` (system, VM, country), `Vp/*` (storage, input), `Wp/*` (MIUI settings), `nA/*` (HIDL binder), `Jf/*` (ResourcesManager), `H1/a` (audio).
