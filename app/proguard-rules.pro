-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers enum * { *; }

# Keep JNI bridge and native DTOs intact
-keep class ru.stormgames.grafx.NativeCore { *; }
-keep class ru.stormgames.grafx.** { *; }

# Keep app models, preferences, RetroAchievements, and Dual-Mirror Updater DTOs
-keep class com.stormgrafx.emulator.model.** { *; }
-keep class com.stormgrafx.emulator.data.** { *; }
-keep class com.stormgrafx.emulator.update.** { *; }
-keep class com.stormgrafx.emulator.vulkandriver.** { *; }
-keep class com.stormgrafx.emulator.sgw.** { *; }

# Keep Parcelables & standard JSON/Coil integrations
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
-keep class org.json.** { *; }
-keep class coil.** { *; }
-keep class * implements coil.fetch.Fetcher { *; }
-keep class * implements coil.fetch.Fetcher$Factory { *; }
