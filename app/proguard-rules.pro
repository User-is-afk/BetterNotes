# kotlinx.serialization: keep generated serializers for the page log classes.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class me.myraclez.betternotes.** {
    *** Companion;
}
-keepclasseswithmembers class me.myraclez.betternotes.** {
    kotlinx.serialization.KSerializer serializer(...);
}
