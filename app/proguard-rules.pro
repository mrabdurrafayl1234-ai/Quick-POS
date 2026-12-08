# Add project specific ProGuard / R8 rules here.
# Preserve line numbers and file attributes for readable release crash traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room Database, generated implementations, and entities
-keep class * extends androidx.room.RoomDatabase
-keep class com.example.data.local.*_Impl { *; }
-keepclassmembers class com.example.data.local.** {
    <init>(...);
}

# AndroidX Biometric prompt callbacks
-keep class androidx.biometric.** { *; }
-dontwarn androidx.biometric.**

# FileProvider & Application/Activity manifest entry points
-keep class androidx.core.content.FileProvider { *; }
-keep class com.example.QuickPosApplication { *; }
-keep class com.example.MainActivity { *; }
