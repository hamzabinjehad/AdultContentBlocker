# Hisn release shrinking. R8 removes unused code (most of material-icons-extended) and
# unused resources; nothing is renamed, so crash traces and diagnostics stay readable
# without a mapping file.
-dontobfuscate

# TensorFlow Lite's JNI layer calls back into these Java classes by name.
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**

# The visual engine's WebView calls HisnResult.result(id, answer) from JavaScript.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Direct build: the on-phone "make it stay" setup. The SPAKE2 helper and Conscrypt are reached
# from native code and by reflection.
-keep class io.github.muntashirakon.crypto.spake2.** { *; }
-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn io.github.muntashirakon.adb.**

# Unlure Plus: the Play store is found by reflection (UnrotPlus.kt), so keep it and its constructor.
-keep class app.hisn.android.plus.PlayPlusStore { <init>(); }
