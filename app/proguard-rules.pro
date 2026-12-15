# Project-specific R8 rules. Libraries ship their own consumer rules.

# NewPipe Extractor and its dependencies (from NewPipe's app/proguard-rules.pro,
# GPL-3.0-or-later, NewPipe contributors). core:extractor ships the same rules in
# META-INF/proguard; they are repeated here because R8 may not read that file from a project
# module, and losing them breaks playback in release builds only. CI checks that they apply.

# Time-ago patterns are loaded by class name, one per language.
-keep class org.schabi.newpipe.extractor.timeago.patterns.** { *; }

# Rhino runs YouTube's player JavaScript (signature and "n" parameter decoding: without it,
# every stream URL is rejected). It loads its standard objects and engine by class name.
-keep class org.mozilla.javascript.* { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.javascript.engine.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.JavaToJSONConverters
-dontwarn org.mozilla.javascript.tools.**
-keep class javax.script.** { *; }
-dontwarn javax.script.**
-keep class jdk.dynalink.** { *; }
-dontwarn jdk.dynalink.**

# Exception names stay readable in playback error reports.
-keepnames class * extends java.lang.Throwable
