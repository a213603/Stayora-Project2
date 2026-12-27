
// Top-level build file

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false

    // Firebase Google Services plugin
    id("com.google.gms.google-services") version "4.6.0" apply false
}
