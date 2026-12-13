# App and core models are small; keep them intact (kotlinx-serialization, Room mapping).
-keep class com.gamesbacklog.core.** { *; }
-keep class com.gamesbacklog.app.data.** { *; }
-keepattributes *Annotation*, InnerClasses, Signature
-dontwarn org.slf4j.**
-keep class com.gamesbacklog.app.widget.** { *; }
