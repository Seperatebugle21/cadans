# The core stores enum names and serial names in its documents, so they must survive shrinking.
-keepclassmembers enum app.cadans.** { *; }
-keepnames class app.cadans.**
-dontwarn org.slf4j.**
