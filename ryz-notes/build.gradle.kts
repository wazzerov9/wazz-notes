plugins {
    id("com.android.application") version "8.6.1" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
}

gradle.buildFinished {
    failure?.let { f ->
        var e: Throwable? = f
        while (e != null) { println("::error::BUILDFAIL " + e.toString().replace("\n", " | ")); e = e.cause }
    }
}

try {
    val internal = gradle as org.gradle.api.internal.GradleInternal
    internal.services.get(org.gradle.internal.logging.LoggingManagerInternal::class.java)
        .addOutputEventListener { event ->
            if (event is org.gradle.internal.logging.events.LogEvent &&
                event.logLevel == org.gradle.api.logging.LogLevel.ERROR) {
                println("::error::KOT " + event.message.replace("\n", " | "))
            }
        }
} catch (e: Exception) { println("::error::LOGHOOK " + e) }
