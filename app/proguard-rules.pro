# Kotlinx Serialization (Navigation Compose Type-Safe routes & Backup JSON DTOs)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.krono.app.**$$serializer { *; }
-keepclassmembers class com.krono.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.krono.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room entities and database
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# WorkManager Hilt workers
-keepclassmembers class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters, ...);
}
