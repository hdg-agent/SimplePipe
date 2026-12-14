# R8 rules for NewPipe Extractor and its dependencies, applied automatically to apps that
# depend on core:extractor. Adapted from NewPipe's proguard-rules.pro (GPL-3.0-or-later).

# Time-ago patterns are loaded by reflection.
-keep class org.schabi.newpipe.extractor.timeago.patterns.** { *; }

# Rhino runs YouTube's player JavaScript and generates classes at runtime.
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.JavaToJSONConverters
-dontwarn org.mozilla.javascript.tools.**
-keep class javax.script.** { *; }
-dontwarn javax.script.**
-keep class jdk.dynalink.** { *; }
-dontwarn jdk.dynalink.**

# Protobuf lite reads message fields by reflection.
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}

# kotlinx.serialization classes of the extractor.
-keep,includedescriptorclasses class org.schabi.newpipe.**$$serializer { *; }
-keepclassmembers class org.schabi.newpipe.** {
    *** Companion;
}
-keepclasseswithmembers class org.schabi.newpipe.** {
    kotlinx.serialization.KSerializer serializer(...);
}
