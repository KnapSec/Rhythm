# Rhythm R8 / ProGuard rules.
#
# Minification is currently disabled (see app/build.gradle.kts). These rules are
# staged here so that enabling R8 later is a small, isolated, reviewable change
# rather than a scramble.
#
# Room, WorkManager, Compose and Glance all ship consumer rules, so most of this is
# belt-and-braces for the reflection-driven paths.

# Keep line numbers so an on-device crash log (we have no crash-reporting backend
# by design) is still readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlin metadata is needed by Room's generated code and by reflection-based serialisation.
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisible*Annotations

# Room generated implementations.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn androidx.room.paging.**

# WorkManager instantiates Workers reflectively by class name.
-keep class * extends androidx.work.ListenableWorker { <init>(...); }

# Glance app widget receivers are referenced from the manifest.
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }

# Broadcast receivers declared in the manifest are kept automatically, but the
# alarm pipeline's data classes cross process/serialisation boundaries.
-keep class com.knapsec.rhythm.alarm.** { *; }
