# رَوَند — قوانین R8/ProGuard برای کاهش حجم بدون آسیب به ML Kit و CameraX
-dontwarn kotlinx.coroutines.**
-dontwarn com.google.mlkit.**
-keep class ir.ravand.app.v2.ApiModelsKt { *; }
-keep class ir.ravand.app.v2.** { *; }
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class androidx.camera.** { *; }
