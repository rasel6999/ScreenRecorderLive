# FFmpeg (JavaCPP) finds its native classes and fields by reflection and JNI.
-keep class org.bytedeco.** { *; }
-dontwarn org.bytedeco.**

# JNA: the Windows capture exclusion and the global shortcuts call native code through interfaces.
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.Library { *; }
-keep class * implements com.sun.jna.Callback { *; }
-keep class * extends com.sun.jna.Structure { *; }
-dontwarn com.sun.jna.**

# Global shortcuts (jkeymaster) use JNA structures and callbacks.
-keep class com.tulskiy.keymaster.** { *; }
-dontwarn com.tulskiy.keymaster.**
-dontwarn org.slf4j.**

# Skiko and Compose load native code by name.
-keep class org.jetbrains.skiko.** { *; }
-keep class org.jetbrains.skia.** { *; }
-dontwarn org.jetbrains.skiko.**

-keep class kotlinx.coroutines.swing.** { *; }
-dontwarn kotlinx.coroutines.debug.**
-dontwarn kotlinx.coroutines.**

# Our own app is small; keep it whole so stack traces stay readable.
-keep class com.macwap.screenrecorder.** { *; }
