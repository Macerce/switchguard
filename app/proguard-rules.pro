# org.json ve OkHttp kendi kurallarını getirir; ek kural gerekmiyor.

# QR komutu tarayıcısı (ML Kit code scanner): bileşenleri yansımayla bulunur; R8 tam kipte siliniyordu (2.73.0 çökmesi).
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_code_scanner.** { *; }
-keep class com.google.android.gms.internal.mlkit_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-keep class com.google.firebase.components.** { *; }
