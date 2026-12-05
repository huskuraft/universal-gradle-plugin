package dev.huskuraft.universal.gradle.targets

import groovy.json.JsonSlurper

/**
 * Reads the targets index Universal API publishes as common-api:<version>:targets@json: the loader jars
 * it has for each Minecraft version, and the bridges of each integration.
 */
class TargetIndex {

    static final int FORMAT_VERSION = 1

    private final Map index

    private TargetIndex(Map index) {
        this.index = index
    }

    static TargetIndex parse(String text) {
        def index = new JsonSlurper().parseText(text) as Map
        if (index.formatVersion > FORMAT_VERSION) {
            throw new IllegalStateException("Targets index format ${index.formatVersion} is newer than ${FORMAT_VERSION}, update the universal plugin")
        }
        return new TargetIndex(index)
    }

    /**
     * Returns a target for each loader jar built for a version from {@code from} to {@code to}, keyed like a
     * targets map: the version it is built for, then the other versions it serves. A missing bound or an
     * empty list of loaders means all of them.
     */
    Map<List<String>, List<String>> getTargets(String from, String to, List<String> loaders) {
        def versions = new TreeMap<String, Set<String>>({ a, b -> compareVersions(a, b) } as Comparator)
        def apis = [:].withDefault { [] }
        for (loader in loaders ?: index.loaders.keySet()) {
            for (target in getLoader(loader).targets) {
                if ((from == null || compareVersions(target.minecraft, from) >= 0) && (to == null || compareVersions(target.minecraft, to) <= 0)) {
                    versions.computeIfAbsent(target.minecraft) { [] as Set }.addAll(target.versions)
                    apis[target.minecraft] << getLoader(loader).artifact
                }
            }
        }
        return versions.collectEntries(new LinkedHashMap<List<String>, List<String>>()) { minecraft, served ->
            [[minecraft] + (served - minecraft).sort { a, b -> compareVersions(b, a) }, apis[minecraft]]
        }
    }

    String getBridgeArtifact(String integration, String loader, String minecraft) {
        def bridge = getIntegration(integration).bridges[loader]
        return bridge?.minecraft?.contains(minecraft) ? bridge.artifact : null
    }

    private Map getLoader(String name) {
        if (!index.loaders.containsKey(name)) {
            throw new IllegalStateException("Unknown loader '${name}', expected one of ${index.loaders.keySet().join(", ")}")
        }
        return index.loaders[name]
    }

    private Map getIntegration(String artifact) {
        def integration = index.integrations.values().find { it.artifact == artifact }
        if (integration == null) {
            throw new IllegalStateException("Unknown integration '${artifact}', expected one of ${index.integrations.values()*.artifact.join(", ")}")
        }
        return integration
    }

    static int compareVersions(String a, String b) {
        def x = a.tokenize(".")*.toInteger()
        def y = b.tokenize(".")*.toInteger()
        for (int i = 0; i < Math.max(x.size(), y.size()); i++) {
            def result = (x[i] ?: 0) <=> (y[i] ?: 0)
            if (result != 0) {
                return result
            }
        }
        return 0
    }
}
