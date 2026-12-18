# HowToCook TV：release 暂不开启混淆（isMinifyEnabled = false），保留规则备用。
# kotlinx.serialization 生成的 serializer 需要保留。
-keepclassmembers class com.yexingyu.howtocook.tv.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.yexingyu.howtocook.tv.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
