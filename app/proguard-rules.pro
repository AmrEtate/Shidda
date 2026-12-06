# Phase 9 — ProGuard / R8 rules for the release build.
# Keep rules for everything the app reaches by name, reflection, or
# from the manifest, so shrinking never breaks a release APK.

# --- BackupMetadata (Phase 8) -------------------------------------------
# Written to / read from metadata.json by field name via JSONObject,
# so the class, its fields and its companion must keep their names.
-keep class com.shidda.app.data.backup.BackupMetadata { *; }
-keepclassmembers class com.shidda.app.data.backup.BackupMetadata { *; }

# --- Room entities and DAOs (Phase 1) ------------------------------------
# Room generates code against the entity classes and their fields at
# runtime; obfuscating them corrupts the schema and the migrations.
-keep class com.shidda.app.data.db.** { *; }
-keepclassmembers class com.shidda.app.data.db.** { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }

# --- Manifest components --------------------------------------------------
# Referenced by class name from AndroidManifest.xml; R8 must not
# rename or strip them.
-keep class com.shidda.app.service.reminders.BootReceiver { *; }
-keep class com.shidda.app.service.timer.RestTimerService { *; }
-keep class com.shidda.app.MainActivity { *; }
-keep class com.shidda.app.ShiddaApplication { *; }

# --- WorkManager workers (Phase 7) ----------------------------------------
# Instantiated by class name from WorkManager's WorkerFactory.
-keep class com.shidda.app.service.reminders.DailyReminderWorker { *; }
-keep class com.shidda.app.service.reminders.MissedDaysWorker { *; }
-keep class * extends androidx.work.Worker { *; }
-keep class * extends androidx.work.ListenableWorker { *; }

# --- Room / SQLite helpers -------------------------------------------------
-keep class androidx.sqlite.db.** { *; }
-dontwarn androidx.room.paging.**
