pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com[.]android.*")
                includeGroupByRegex("com[.]google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        exclusiveContent {
            forRepository { maven("https://artifact.bytedance.com/repository/Volcengine") }
            filter { includeGroupByRegex("com[.]pico([.].*)?") }
        }
        google()
        mavenCentral()
        maven("https://maven.aliyun.com/repository/google")
        maven("https://maven.aliyun.com/repository/public")
        maven("https://artifact.bytedance.com/repository/Volcengine") {
            name = "PicoTransitiveDependencies"
        }
    }
}

rootProject.name = "openbrush-spatial-source-review"
include(":app")
