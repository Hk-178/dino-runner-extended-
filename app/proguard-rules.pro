# Dino Runner R8/ProGuard rules

# Keep app models/state that may be serialized or reflected
-keep class com.example.dinorunner.** { *; }

# Compose runtime
-keep class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**

# DataStore / protobuf (preferences)
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn androidx.datastore.preferences.protobuf.**

# Kotlin metadata / coroutines
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-dontwarn kotlin.**
-dontwarn kotlinx.coroutines.**

# Keep enums
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
