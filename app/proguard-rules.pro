# PickSpark R8 rules
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontwarn org.jetbrains.annotations.**

# kotlinx.serialization（手工 JsonElement 解析，保留序列化相关默认能力）
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
    static <1>$serializer *;
}
