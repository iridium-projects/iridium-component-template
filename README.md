# iridium-component-template

Template for an Iridium component. Copy this repository, rename the project, then implement a framework slot.

```kotlin
plugins {
    id("io.iridium4j.component")
}

iridiumComponent {
    provides.set("web-server")
}
```

Slots: `web-server`, `json`. Declaring this module in an app replaces the default for that slot. Two providers of the same slot fail the build.

```kotlin
dependencies {
    implementation("io.iridium4j:iridium-component-template")
}
```

The plugin writes `META-INF/iridium/component.properties`. The app plugin reads that at compile time.
