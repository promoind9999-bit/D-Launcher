# Keep kotlinx.serialization generated classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.dlauncher.tv.**$$serializer { *; }
-keepclassmembers class com.dlauncher.tv.** {
    *** Companion;
}
-keepclasseswithmembers class com.dlauncher.tv.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep dadb and okio
-keep class dadb.** { *; }
-dontwarn dadb.**
-dontwarn okio.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# Keep NanoHTTPD
-keep class fi.iki.elonen.** { *; }
-dontwarn fi.iki.elonen.**

# Keep ZXing
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
