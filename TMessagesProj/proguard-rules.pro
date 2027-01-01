-keep public class com.google.android.gms.* { public *; }
-keepnames @com.google.android.gms.common.annotation.KeepName class *
-keepclassmembernames class * {
    @com.google.android.gms.common.annotation.KeepName *;
}

-keep @interface androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclasseswithmembers class * { @androidx.annotation.Keep *; }

# R8 removes the constructor call of an unused library object but keeps its new-instance.
# ART registers the finalizer at allocation, so such a Path is finalized with mNativePath == 0,
# and on Android 6-7.1 the native Path finalizer dereferences it (SIGSEGV in FinalizerDaemon).
# Calls to kept constructors are never dropped, and kept Path fields keep their constructed values.
-keepclassmembers class * extends android.graphics.Path {
    <init>(...);
}
-keepclassmembers,allowobfuscation class * {
    android.graphics.Path *;
    android.graphics.Path[] *;
}

# org.webrtc and org.jni_zero: TMessagesProj_Modules/webrtc/consumer-rules.pro
# org.telegram.messenger: only the names that native code and reflection resolve at runtime.
# Before changing these rules see TMessagesProj/proguard-checklist.md and run Tools/r8_keep_check.py.
# Static JNI exports Java_org_telegram_messenger_<Class>_<method> (Utilities, Intro, MediaController, MrzRecognizer).
-keepclasseswithmembers,includedescriptorclasses class org.telegram.messenger.* {
    native <methods>;
}
# Optional Rust music/LRC kernels: exact Java_* exports, version checked in JNI.
-keepclasseswithmembers,includedescriptorclasses class org.telegram.ui.music.LrcParser {
    private static native byte[] nativeParseLrc(byte[]);
}
-keepclasseswithmembers,includedescriptorclasses class org.telegram.ui.music.MusicLibraryFilter {
    private static native int[] projectNative(char[], int[], int[], boolean[], char[], int, int);
}
# Optional R3 typed static JNI entry points must retain exact owner and method names.
-keepclasseswithmembers,includedescriptorclasses class org.telegram.ui.music.ArtworkBlur {
    static native boolean nativeBlur(int[], int, int, int);
}
-keepclasseswithmembers,includedescriptorclasses class org.telegram.messenger.EmojiRustBridge {
    native <methods>;
}
-keepclasseswithmembers,includedescriptorclasses class org.telegram.messenger.video.PcmConversionNative {
    native <methods>;
}
-keepclasseswithmembers,includedescriptorclasses class org.telegram.ui.Components.yumior.YumiorOrbitPhysics {
    native <methods>;
}
-keepclasseswithmembers,includedescriptorclasses class org.telegram.utils.roundvideo.RoundVideoInsetKernel {
    native <methods>;
}
-keepclasseswithmembers,includedescriptorclasses class org.telegram.messenger.yumigram.media.StaticSvgPathNative {
    private static native int[] nativeRead(java.lang.String);
}
-keepclasseswithmembers,includedescriptorclasses class org.telegram.messenger.audioinfo.mp3.Id3Unsynchronization {
    private static native int nativeCompact(byte[]);
}
-keepclasseswithmembers,includedescriptorclasses class org.telegram.ui.Components.Paint.Views.StickerMaskBoundary {
    native <methods>;
}
-keepclasseswithmembers,includedescriptorclasses class org.telegram.ui.VoiceLive.VoiceDustTripletSort {
    native <methods>;
}
-keepclasseswithmembers,includedescriptorclasses class org.telegram.ui.Stories.recorder.CaptionPcmNative {
    native <methods>;
}
-keepclasseswithmembers,includedescriptorclasses class org.telegram.ui.Components.voip.AvatarI420Kernel {
    native <methods>;
}
# gifvideo.cpp: FindClass + GetMethodID, called from the native reader.
-keep class org.telegram.messenger.AnimatedFileDrawableStream {
    int read(int, int);
    void cancel();
    boolean isFinishedLoadingFile();
    boolean isCanceled();
    java.lang.String getFinishedFilePath();
}
# NotificationBadge.BADGERS holds class literals, instances are made with Class.newInstance().
-keep class org.telegram.messenger.NotificationBadge$* implements org.telegram.messenger.NotificationBadge$Badger {
    <init>();
}
-keep class org.telegram.messenger.camera.* { *; }
-keep class org.telegram.messenger.secretmedia.* { *; }
-keep class org.telegram.messenger.support.* { *; }
-keep class org.telegram.messenger.support.* { *; }
-keep class org.telegram.messenger.time.* { *; }
-keep class org.telegram.messenger.video.* { *; }
-keep class org.telegram.messenger.voip.* { *; }
-keep class org.telegram.SQLite.** { *; }
-keep class org.telegram.tgnet.ConnectionsManager { *; }
-keep class org.telegram.tgnet.NativeByteBuffer { *; }
-keep class org.telegram.tgnet.RequestTimeDelegate { *; }
-keep class org.telegram.tgnet.RequestDelegate { *; }
-keep class org.telegram.ui.Stories.recorder.FfmpegAudioWaveformLoader { *; }
-keep class androidx.mediarouter.app.MediaRouteButton { *; }
-keepclassmembers class ** {
    @android.webkit.JavascriptInterface <methods>;
}

-keep class org.telegram.utils.code.highlight.PrismaHighlighter {
    private static native <methods>;
}

# https://developers.google.com/ml-kit/known-issues#android_issues
-keep class com.google.mlkit.nl.languageid.internal.LanguageIdentificationJni { *; }

# WidgetSandbox: JNI_OnLoad uses RegisterNatives; backend methods are called by native workers.
-keep class org.telegram.utils.twidget.WidgetSandboxNative { *; }
# The client's share (filters, gesture arbiter) in the client library: static Java_* exports, resolved by name.
-keepclasseswithmembers,includedescriptorclasses class org.telegram.utils.twidget.WidgetClientNative {
    native <methods>;
}
-keep class org.telegram.utils.twidget.WidgetSandboxBackend { *; }
# The isolated engine process's backend (WidgetEngineService): the same JNI callbacks.
-keep class org.telegram.utils.twidget.WidgetEngineBackend { *; }
# The app zygote instantiates it by the name in the manifest (android:zygotePreloadName).
-keep class org.telegram.utils.twidget.WidgetEnginePreload { *; }

# Huawei Services
-keep class com.huawei.hianalytics.**{ *; }
-keep class com.huawei.updatesdk.**{ *; }
-keep class com.huawei.hms.**{ *; }

# Don't warn about checkerframework and Kotlin annotations
-dontwarn org.checkerframework.**
-dontwarn javax.annotation.**

-keep class io.nano.tex.** {*;}

-keep class org.telegram.tgnet.** { *; }
# Generated classes of all TL methods: the MTProto log writes the fields by their names, the method itself by getName()
-keepclassmembers,allowshrinking class org.telegram.tlgen.** { !static <fields>; }

# MVEL's optional JSR-223 adapter references Java scripting APIs not present on Android.
-dontwarn javax.script.**
-dontwarn org.mvel2.jsr223.**
# With shrinking disabled, mp4parser's desktop-only JPEG track class is retained
# and references AWT classes that do not exist on Android.
-dontwarn java.awt.**
-dontwarn javax.imageio.**
# Chaquopy/Python resolves Java classes by name at runtime. Keep the whole
# application namespace (including nested observer/callback interfaces) so no
# class referenced only from Python can be shrunk away. This replaces the old
# one-by-one -keep whitelist which kept breaking with each new SDK import.
-keep class org.telegram.messenger.** { *; }
-keep class org.telegram.ui.** { *; }
-keep class org.telegram.tgnet.** { *; }
-keep class com.exteragram.messenger.** { *; }
-keep class de.robv.android.xposed.** { *; }
-keep class org.mvel2.** { *; }
-keep class com.android.dx.** { *; }
-keep class com.chaquo.python.** { *; }

# llama.cpp JNI exports are resolved through native registration and model handles.
-keep class dev.ffmpegkit.llama.** { *; }

# JLatexMath: macro/atom classes are loaded reflectively by Class.forName
-keep class org.scilab.forge.jlatexmath.** { *; }
-keep class ru.noties.jlatexmath.** { *; }
-dontwarn org.scilab.forge.jlatexmath.**

# Chaquopy resolves Java classes from Python by their original package/class names
# (com.exteragram.messenger.utils.AppUtils, org.telegram.messenger.BuildVars,
# org.telegram.messenger.yumigram.PluginConfig, ...). R8 obfuscation renames them,
# which makes the Python SDK bootstrap fail with "No module named 'com'".
# exteraGram ships with obfuscation disabled for the same reason.
#
# Shrinking is disabled as well: with minify enabled R8 still removes classes that
# only Python references (Callback3Return, NotificationCenter$Delegate, ...),
# one per rebuild. This app ships the full dex; plugin SDK correctness wins.
-dontobfuscate
-dontoptimize
-dontshrink
