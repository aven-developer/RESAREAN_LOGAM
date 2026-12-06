# Proguard / R8 Rules — ScrapMetal Pro
# =====================================================
# Versi lengkap dengan perbaikan untuk Room Entities,
# Hilt, Firebase, Kotlinx Serialization, dan Coroutines
# =====================================================

# =====================================================
# ROOM DATABASE
# =====================================================
# FIX: Harus keep class field-nya juga, bukan hanya class-nya!
# Tanpa { *; } Room bisa gagal membaca/menulis kolom saat obfuscation.
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep @androidx.room.Database class * { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class * extends androidx.room.migration.Migration { *; }

# Jaga semua entity Room dari package data agar tidak di-obfuscate
-keep class com.scrapmetal.pro.data.local.entity.** { *; }
-keep class com.scrapmetal.pro.data.local.dao.** { *; }

-dontwarn androidx.room.paging.**

# =====================================================
# HILT / DAGGER
# =====================================================
# FIX: Hilt generated class (Hilt_*) harus dijaga agar DI tidak rusak
-keep class dagger.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ActivityComponentManager { *; }
-keepnames @dagger.hilt.android.lifecycle.HiltViewModel class * extends androidx.lifecycle.ViewModel
-keep class **_HiltModules { *; }
-keep class **_HiltModules$* { *; }
-keep class **_Provide*Factory { *; }
-keep class **_Factory { *; }
-keep class *_MembersInjector { *; }
-keep class dagger.hilt.** { *; }

# =====================================================
# FIREBASE
# =====================================================
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.firebase.firestore.** { *; }

# FIX: Model domain yang di-serialize ke Firestore harus dijaga
-keep class com.scrapmetal.pro.domain.model.** { *; }
-keep class com.scrapmetal.pro.data.remote.dto.** { *; }

# =====================================================
# RETROFIT + OKHTTP
# =====================================================
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class retrofit2.** { *; }
-keepattributes Exceptions
-keepclassmembernames interface * {
    @retrofit2.http.* <methods>;
}

# =====================================================
# KOTLIN SERIALIZATION
# =====================================================
-keepattributes InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class **$$serializer { native <methods>; }
-keep @kotlinx.serialization.Serializable class * { *; }
-keepclassmembers @kotlinx.serialization.Serializable class * {
    *** Companion;
    *** serializer(...);
    <fields>;
}

# =====================================================
# KOTLIN COROUTINES
# =====================================================
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# =====================================================
# NAVIGATION COMPONENT (Safe Args)
# =====================================================
-keep class * extends androidx.navigation.NavDirections { *; }
-keepclassmembers class ** {
    public static ** getInstance();
}

# =====================================================
# PARCELABLE
# =====================================================
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# =====================================================
# MPAndroidChart
# =====================================================
-keep class com.github.mikephil.charting.** { *; }

# =====================================================
# COIL
# =====================================================
-keep class coil.** { *; }
-dontwarn coil.**

# =====================================================
# VIEW BINDING
# =====================================================
-keep class * implements androidx.viewbinding.ViewBinding {
    public static *** inflate(...);
    public static *** bind(android.view.View);
}

# =====================================================
# GENERAL DEBUGGING INFO
# =====================================================
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
