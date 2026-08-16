// Root build. Shared coordinates only; each module owns its plugins/deps so the
// build stays legible as modules are added. A buildSrc convention plugin can
// absorb the per-module boilerplate once there are several modules.
allprojects {
    group = "com.jdttest"
    version = "0.1.0"

    repositories {
        mavenCentral()
    }
}
