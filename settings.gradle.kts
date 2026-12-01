pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }   // RootEncoder (screen capture + encoder + SRT/RTMP sender)
    }
}
rootProject.name = "CaptureStudioPhone"
include(":app")
