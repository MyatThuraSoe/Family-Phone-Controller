# Add project specific ProGuard rules here.

# Keep data classes for Gson serialization
-keep class com.familyreceiver.app.data.model.** { *; }
-keep class com.google.gson.** { *; }

# Ktor
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**

# Netty
-dontwarn sun.misc.**
-keep class io.netty.** { *; }

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
