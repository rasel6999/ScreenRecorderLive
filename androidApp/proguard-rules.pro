# RootEncoder (RTMP/RTSP streaming) builds encoders and sockets reflectively in places; keep it whole.
-keep class com.pedro.** { *; }
-dontwarn com.pedro.**

# Keep line numbers so Play Console crash reports stay readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ML Kit (facecam background segmentation) finds its components by reflection on no-arg constructors.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keep class com.google.mlkit.** { <init>(); }
-keep class com.google.android.gms.internal.mlkit_vision_** { *; }
-dontwarn com.google.mlkit.**

# The AdMob SDK brings WorkManager, whose Room database is created by reflection at app start.
# Without these R8 strips the generated class and the app crashes on launch.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class androidx.work.impl.** extends androidx.room.RoomDatabase { *; }
