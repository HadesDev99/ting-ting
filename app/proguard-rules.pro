# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /sdk/tools/proguard/proguard-android.txt

# Keep Room database, entities, and DAOs generated via KSP
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-dontwarn androidx.room.paging.**

# Keep core Android services, receivers, and FileProvider
-keep class com.tuan.tingting.TingTingApp { *; }
-keep class com.tuan.tingting.service.** { *; }
-keep class androidx.core.content.FileProvider { *; }

# Keep Kotlin coroutines metadata & DataStore
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**
