# Everybody can read the source, so names have nothing to hide. A report about a fault is useless without them.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
# The core stores enum names and serial names in its documents, so they must survive shrinking.
-keepclassmembers enum app.cadans.** { *; }
-keepnames class app.cadans.**
-dontwarn org.slf4j.**
# Only an annotation inside Guava, not present at runtime.
-dontwarn com.google.j2objc.annotations.**
