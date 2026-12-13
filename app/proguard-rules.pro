# Room reads entity fields and type converters by name.
-keep class lk.rupeepulse.app.core.database.entity.** { *; }
-keep class lk.rupeepulse.app.core.database.model.** { *; }
-keep class lk.rupeepulse.app.core.database.FinanceConverters { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Kotlinx Serialization (backup DTOs and Navigation routes).
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault,InnerClasses,Signature,EnclosingMethod
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class ** {
    public static ** INSTANCE;
}
-keepclassmembers class <1> {
    public static <1> INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class lk.rupeepulse.app.**$$serializer { *; }
-keepclassmembers class lk.rupeepulse.app.**$$serializer {
    *** Companion;
}
-keep class lk.rupeepulse.app.ui.navigation.** { *; }
-keep class lk.rupeepulse.app.service.EditCategoryRoute { *; }
-keep class lk.rupeepulse.app.service.LedgerDetailRoute { *; }
-keep class lk.rupeepulse.app.core.security.LedgerBackup { *; }
-keep class lk.rupeepulse.app.core.security.BackupAccount { *; }
-keep class lk.rupeepulse.app.core.security.BackupCategory { *; }
-keep class lk.rupeepulse.app.core.security.BackupRule { *; }
-keep class lk.rupeepulse.app.core.security.BackupTransaction { *; }

# Hilt generates members injectors and entry points that are loaded by name.
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }
-keepclasseswithmembers class * {
    @dagger.* <methods>;
}
-keepclasseswithmembers class * {
    @javax.inject.* <methods>;
}
-keep class **_HiltModules* { *; }
-keep class **Hilt_* { *; }
-keep class lk.rupeepulse.app.ui.widget.WidgetEntryPoint { *; }

# Vico looks up chart components reflectively.
-keep class com.patrykandpatrick.vico.** { *; }
-dontwarn com.patrykandpatrick.vico.**

# Glance instantiates the widget callback from a class name stored in the pending intent.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { *; }
-keep class lk.rupeepulse.app.ui.widget.RupeePulseWidget { *; }
-keep class lk.rupeepulse.app.ui.widget.RupeePulseWidgetReceiver { *; }

# WorkManager constructs the reminder worker by class name.
-keep class lk.rupeepulse.app.service.BillReminderWorker { *; }

# SQLCipher JNI. R8 full mode must not rename these entry points.
-keep class net.zetetic.database.** { *; }
-keep class net.zetetic.database.sqlcipher.** { *; }
-keepclasseswithmembernames class net.zetetic.database.sqlcipher.** {
    native <methods>;
}
-dontwarn net.zetetic.database.**

# security-crypto / Tink wraps the database passphrase.
-keep class androidx.security.crypto.** { *; }
-dontwarn androidx.security.crypto.**
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**

-repackageclasses
-allowaccessmodification

# Release builds drop debug and verbose logs. Warnings and errors stay.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
