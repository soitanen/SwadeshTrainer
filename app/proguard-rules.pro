# Правила R8 для релизной сборки. kotlinx-serialization и Compose поставляют
# собственные consumer-правила; здесь только проектные исключения.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers class com.swadesh.trainer.** {
    *** Companion;
}
-keepclasseswithmembers class com.swadesh.trainer.** {
    kotlinx.serialization.KSerializer serializer(...);
}
