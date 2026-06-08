pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "recallai-mobile"

include(
    ":app",
    ":core-audio",
    ":core-stt",
    ":core-embed",
    ":core-llm",
    ":core-store",
    ":core-rag",
    ":core-diarize",
    ":models",
    ":benchmark",
)
