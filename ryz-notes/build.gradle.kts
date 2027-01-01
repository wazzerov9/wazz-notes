plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
}

gradle.buildFinished {
    failure?.let { f ->
        var e: Throwable? = f
        while (e != null) { println("::error::BUILDFAIL " + e.toString().replace("\n", " | ")); e = e.cause }
    }
}
