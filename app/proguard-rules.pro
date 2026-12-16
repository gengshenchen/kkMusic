-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.karl.kkmusic.data.remote.**$$serializer { *; }
-keepclassmembers class com.karl.kkmusic.data.remote.** {
    *** Companion;
}
-keepclasseswithmembers class com.karl.kkmusic.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Glance ActionCallback subclasses instantiated via reflection
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# Keep Media3 HLS MediaSource factory instantiated via reflection by DefaultMediaSourceFactory
-keep class androidx.media3.exoplayer.hls.HlsMediaSource$Factory {
    *;
}
