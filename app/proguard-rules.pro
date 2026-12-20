# SnapTask ProGuard & R8 Full-Mode Rules (Kotlin 2.0 + Compose + Glance 1.1.1 + CameraX 1.4.1 + Room v4)

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Strip verbose/debug logging calls in release builds to save CPU and RAM
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}

# Room Database v4 rules
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.snaptask.app.data.local.Converters { *; }
-keep class com.snaptask.app.data.local.** { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-dontwarn androidx.room.paging.**

# Keep Data Models, Enums & Preferences for reflection/serialization/rememberSaveable
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class com.snaptask.app.domain.model.** { *; }
-keep class com.snaptask.app.data.preferences.** { *; }
-keep class com.snaptask.app.ui.ScreenState { *; }
-keep class com.snaptask.app.tile.SnapTaskQuickTileService { *; }

# Jetpack Glance 1.1.1 AppWidgets, Protobuf, DataStore, WorkManager Sessions & ActionCallbacks
-keep class com.snaptask.app.widget.** { *; }
-keep public class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep public class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep public class * implements androidx.glance.appwidget.action.ActionCallback { *; }
-keep class * implements androidx.glance.action.Action { *; }
-keep class * extends androidx.glance.state.GlanceStateDefinition { *; }
-keep class androidx.glance.** { *; }
-keepclassmembers class * extends androidx.glance.appwidget.protobuf.GeneratedMessageLite {
    <fields>;
}
-keepclassmembers class * extends androidx.glance.action.ActionParameters$Key {
    *;
}
-keep class androidx.work.** { *; }
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class androidx.datastore.** { *; }
-dontwarn androidx.glance.**
-dontwarn androidx.work.**

# CameraX 1.4.1 Camera2 Config Provider & OEM Hardware Quirks
-keep class androidx.camera.camera2.Camera2Config$DefaultProvider { *; }
-keep class * implements androidx.camera.core.CameraXConfig$Provider { *; }
-keep class * implements androidx.camera.core.impl.Quirk { *; }
-keep class androidx.camera.camera2.internal.compat.quirk.** { *; }
-keep class androidx.camera.core.internal.compat.quirk.** { *; }

# BroadcastReceivers & Reminder Scheduler (Boot, Reminder, Notification Actions)
-keep class com.snaptask.app.reminder.** { *; }
-keep class * extends android.content.BroadcastReceiver { *; }
-keep class com.snaptask.app.reminder.BootReceiver { *; }
-keep class com.snaptask.app.reminder.TaskReminderReceiver { *; }
-keep class com.snaptask.app.reminder.NotificationActionReceiver { *; }

# Coil Image loader rules
-dontwarn coil.**
-keep class coil.** { *; }
