# FishPiX R8 规则
#
# 现状：`FishpiApi` 目前用手写 JSONObject 解析，没有反射，所以规则很少。
# 一旦引入 kotlinx.serialization（已在依赖里），下面这些 keep 是**必须**的：
# 序列化器是编译期生成的 `***$$serializer` 类 + `Companion.serializer()`，
# R8 会把没被直接引用的它们删掉/改名，结果 debug 包一切正常、release 包启动即崩。
# 这也是为什么 release 包必须装真机验证，不能只看 build 成功。

# 注解与泛型签名：@Serializable / @SerialName 等依赖它。
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations, AnnotationDefault, EnclosingMethod

# 生成的序列化器（含嵌套在一个类里的 serializer）。
-keep,includedescriptorclasses class com.fishpix.app.**$$serializer { *; }
# 伴生对象里的 serializer() 工厂。
-keepclassmembers class com.fishpix.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.fishpix.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# 被 @Serializable 标注的类本身不能被裁剪。
-keep @kotlinx.serialization.Serializable class com.fishpix.app.** { *; }

# 枚举的 values()/valueOf()：序列化会用到，R8 有时会标记为无用。
-keepclassmembers enum com.fishpix.app.** {
    *;
}

# OkHttp / Coil / Glasmio 自带 consumer rules，这里只保留必要的 dontwarn，
# 避免 R8 因可选依赖（如 Conscrypt、BouncyCastle）报「missing class」而构建失败。
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn io.github.neoruaa.glasmio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# 保留行号，崩溃栈才可读（配合自建崩溃日志导出）。
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
