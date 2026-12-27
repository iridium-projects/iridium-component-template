pluginManagement {
    repositories {
        mavenLocal {
            mavenContent {
                includeGroupAndSubgroups("io.iridium4j")
                includeGroupAndSubgroups("iridium")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("iridium.settings") version "27.0.0"
}

rootProject.name = "iridium-component-template"
