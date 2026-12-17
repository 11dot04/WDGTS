# R8 rules for WDGTS. The libraries ship their own consumer rules; these cover what the app does by name.

# Readable stack traces: the CI uploads mapping.txt next to every APK, so a crash log can be decoded with retrace.
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# The Breathe widget builds the library's internal click action by name (tapAction() in BreatheWidget.kt), and the
# library is a fast-moving alpha, so it is kept whole rather than guessed at.
-keep class androidx.compose.remote.** { *; }
-dontwarn androidx.compose.remote.**

# The Smartspacer client talks to the Smartspacer app through parcelables and content-provider calls.
-keep class com.kieronquinn.app.smartspacer.sdk.** { *; }
-dontwarn com.kieronquinn.app.smartspacer.sdk.**

# Widget providers are created by class name when widgets are caught up after the screen was off (core/Awake.kt).
# The manifest rules already keep them; this keeps the widget base class and its constructors for the same reason.
-keep class com.wdgts.widgets.ImageWidget { *; }
-keepclassmembers class * extends com.wdgts.widgets.ImageWidget { <init>(); }

# Optional classes some libraries mention but do not ship
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.jetbrains.annotations.**
