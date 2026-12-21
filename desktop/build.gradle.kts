import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.0.20"
    kotlin("plugin.compose") version "2.0.20"
    id("org.jetbrains.compose") version "1.7.0"
}

repositories {
    mavenCentral()
    google()
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.json:json:20240303")               // same JSON API as Android
    implementation("org.apache.pdfbox:pdfbox:2.0.31")       // PDF export
    implementation("net.sf.kxml:kxml2:2.3.0")               // XML pull parser (Excel / Word import)
    implementation("xmlpull:xmlpull:1.1.3.1")
}

compose.desktop {
    application {
        mainClass = "com.teacher.companion.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "TeachingCompanion"
            packageVersion = "1.0.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"   // goes up with every build (build-all.ps1 counts in build-number.txt)
            description = "Teaching Companion for PC"
            includeAllModules = true     // avoids "class not found" surprises in the packaged app
            windows {
                menuGroup = "Teaching Companion"
                shortcut = true
                perUserInstall = true
                upgradeUuid = "6f0c7a54-3b1e-4d62-9a10-5c2f0b7e8d31"
            }
        }
    }
}
