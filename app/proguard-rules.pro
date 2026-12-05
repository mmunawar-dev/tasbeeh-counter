# Proguard and R8 optimization rules for Sakinah
# All libraries (Moshi codegen, Retrofit, OkHttp, Coroutines, AndroidX Fragment/Navigation/WorkManager, Firebase)
# ship their own consumer ProGuard rules. Avoid broad -keep rules so R8 can fully shrink, optimize, and obfuscate.

# Keep source file and line numbers for Crashlytics stack traces
-keepattributes SourceFile,LineNumberTable
