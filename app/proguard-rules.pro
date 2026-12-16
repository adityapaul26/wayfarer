# MapLibre Native 13.7+, Retrofit 2.11+, and Gson 2.11+ ship embedded consumer ProGuard rules.
# Preserve native JNI methods on MapLibre classes without disabling R8 shrinking across the SDK.
-keepclasseswithmembers class org.maplibre.android.** {
    native <methods>;
}
