pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "keysed-kits"
include(":devicekit")   // câmera, galeria, permissões, localização, notificações
include(":utilkit")     // documentos BR, máscaras, dinheiro, datas, CEP, Pix
include(":exemplo")     // app de exemplo em layout XML + testes (não é publicado)
include(":exemplo-compose")   // o mesmo app em Jetpack Compose (não é publicado)
