# Keep Room entities & DAOs
-keep class com.focusshield.app.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn org.jetbrains.annotations.**
