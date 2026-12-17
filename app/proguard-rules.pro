# Keep kotlinx.serialization @Serializable domain models intact for SQLite JSON storage
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class com.captainslog.drivetracker.model.** {
    *;
}
-keep,includedescriptorclasses class com.captainslog.drivetracker.model.**$$serializer { *; }
