-keepattributes *Annotation*
-keep class com.brootp.app.BuildConfig { *; }
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
