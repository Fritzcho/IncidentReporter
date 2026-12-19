# Keep kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.havn.incidentreporter.model.**$$serializer { *; }
-keepclassmembers class app.havn.incidentreporter.model.** {
    *** Companion;
}
-keepclasseswithmembers class app.havn.incidentreporter.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
