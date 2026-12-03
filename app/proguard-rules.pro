# Keep NewPipeExtractor and Rhino scripting engine classes intact under R8
-keep class org.schabi.newpipe.** { *; }
-dontwarn org.schabi.newpipe.**
-keep class org.mozilla.** { *; }
-dontwarn org.mozilla.**
-keep class com.grack.nanojson.** { *; }
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# Keep Kotlinx Serialization models & Room entities
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keepclassmembers class app.harmonia.ytmusic.data.model.** { *; }

# Keep Media3 classes referenced reflectively
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
