# Keep Room entities, DAOs, and database classes
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.inventoryapp.data.local.entity.** { *; }
-keep class com.example.inventoryapp.data.local.Converters { *; }

# Keep enums used by Room / JSON serialization
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep ML Kit / CameraX
-dontwarn com.google.mlkit.**
-keep class com.google.mlkit.** { *; }

# Keep Coil / Coroutines
-dontwarn kotlinx.coroutines.**
