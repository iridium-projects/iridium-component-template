plugins {
    alias(iridiumLibs.plugins.iridium.component)
    id("iridium.java")
    id("iridium.publish")
    id("iridium.test")
}

iridiumComponent {
    provides.set("web-server")
}
