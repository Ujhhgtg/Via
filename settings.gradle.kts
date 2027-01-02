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
        mavenLocal {
            content {
                includeModule("dev.ujhhgtg", "chromium-view-arm64-v8a")
            }
        }
        maven("https://mvn.pkgs.ujhhgtg.dev/") {
            content {
                includeGroupByRegex("dev\\.ujhhgtg(\\..*)?")
            }
        }
        mavenCentral()
        maven("https://maven.mozilla.org/maven2/") {
            content {
                includeGroup("org.mozilla.geckoview")
            }
        }
        maven("https://maven.aliyun.com/repository/public") {
            content {
                includeModule("com.github.promeg", "tinypinyin")
            }
        }
        val gprUser = providers.gradleProperty("gpr.user")
            .orElse(providers.environmentVariable("GITHUB_ACTOR"))
        val gprKey = providers.gradleProperty("gpr.key")
            .orElse(providers.environmentVariable("GITHUB_TOKEN"))
        if (gprUser.isPresent && gprKey.isPresent) {
            maven {
                name = "GitHubPackagesMiuix"
                url = uri("https://maven.pkg.github.com/compose-miuix-ui/miuix")
                credentials {
                    username = gprUser.get()
                    password = gprKey.get()
                }
                content {
                    includeGroup("top.yukonga.miuix.kmp")
                }
            }
        }
    }
}

rootProject.name = "Via"
include(":app", ":engine-api", ":engine-webview", ":engine-gecko", ":engine-chromium")
