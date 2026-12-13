# KSP 生成的插件 supplier 不能被裁剪，否则运行时找不到实现
-keep class com.github.daibiaochen6blip.dayform.generated.** { *; }

# 插件模块中的 @Plugin 类需要保留无参构造
-keep class com.github.daibiaochen6blip.dayform.plugin.** { *; }
