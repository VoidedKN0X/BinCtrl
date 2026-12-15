# kotlinx.serialization models (library ships its own rules; these keep saved history and routes intact).
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keep,includedescriptorclasses class com.vknxworks.binctrl.**$$serializer { *; }
-keepclassmembers class com.vknxworks.binctrl.** {
    *** Companion;
}
-keepclasseswithmembers class com.vknxworks.binctrl.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Google-free: Guava's listenablefuture jar is excluded from the build (see app/build.gradle.kts).
# AndroidX's concurrent-futures still names its interface in classes BinCtrl never uses.
-dontwarn com.google.common.util.concurrent.ListenableFuture

# No debug, verbose or info logging in release builds (BinCtrl's own code doesn't log; this also
# silences libraries).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
