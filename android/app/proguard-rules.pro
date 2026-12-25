# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.catnip.quota.model.**$$serializer { *; }
-keepclassmembers class com.catnip.quota.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.catnip.quota.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
