# Glance chạy qua WorkManager; các lớp dưới đây được tạo bằng reflection nên R8 không thấy ai gọi.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.InputMerger { <init>(); }
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
