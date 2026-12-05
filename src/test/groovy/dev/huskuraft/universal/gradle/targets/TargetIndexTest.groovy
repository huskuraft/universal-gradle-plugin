package dev.huskuraft.universal.gradle.targets

import spock.lang.Specification

class TargetIndexTest extends Specification {

    static final String INDEX = """{
      "formatVersion": 1,
      "loaders": {
        "fabric": { "artifact": "fabric-api", "targets": [
          { "minecraft": "1.20.1", "versions": ["1.20", "1.20.1"] },
          { "minecraft": "1.21.1", "versions": ["1.21", "1.21.1"] },
          { "minecraft": "1.21.8", "versions": ["1.21.6", "1.21.7", "1.21.8"] },
          { "minecraft": "26.3", "versions": ["26.3"] }
        ] },
        "quilt": { "artifact": "quilt-api", "targets": [
          { "minecraft": "1.21.1", "versions": ["1.21", "1.21.1"] }
        ] },
        "forge": { "artifact": "forge-api", "targets": [
          { "minecraft": "1.20.1", "versions": ["1.20", "1.20.1"] },
          { "minecraft": "1.21.1", "versions": ["1.21", "1.21.1"] }
        ] },
        "neoforge": { "artifact": "neoforge-api", "targets": [
          { "minecraft": "1.21.1", "versions": ["1.21", "1.21.1"] },
          { "minecraft": "1.21.8", "versions": ["1.21.7", "1.21.8"] }
        ] }
      },
      "integrations": {
        "open-pac": { "artifact": "open-pac-plugin-api", "bridges": {
          "fabric": { "artifact": "open-pac-fabric-api", "minecraft": ["1.20.1", "1.21.1", "1.21.8", "26.3"] },
          "quilt": { "artifact": "open-pac-fabric-api", "minecraft": ["1.21.1"] },
          "neoforge": { "artifact": "open-pac-neoforge-api", "minecraft": ["1.21.1"] }
        } }
      }
    }"""

    def "getTargets should give one target per loader jar version, built version first"() {
        expect:
        TargetIndex.parse(INDEX).getTargets("1.20.1", "26.3", ["fabric", "forge", "neoforge"]) == [
            ["1.20.1", "1.20"]            : ["fabric-api", "forge-api"],
            ["1.21.1", "1.21"]            : ["fabric-api", "forge-api", "neoforge-api"],
            ["1.21.8", "1.21.7", "1.21.6"]: ["fabric-api", "neoforge-api"],
            ["26.3"]                      : ["fabric-api"],
        ]
    }

    def "getTargets should pick loader jars by the version they are built for"() {
        expect:
        TargetIndex.parse(INDEX).getTargets("1.21", "1.21.8", ["fabric"]) == [
            ["1.21.1", "1.21"]            : ["fabric-api"],
            ["1.21.8", "1.21.7", "1.21.6"]: ["fabric-api"],
        ]
    }

    def "getTargets should give every loader jar without bounds or loaders"() {
        expect:
        TargetIndex.parse(INDEX).getTargets(null, null, []) == [
            ["1.20.1", "1.20"]            : ["fabric-api", "forge-api"],
            ["1.21.1", "1.21"]            : ["fabric-api", "quilt-api", "forge-api", "neoforge-api"],
            ["1.21.8", "1.21.7", "1.21.6"]: ["fabric-api", "neoforge-api"],
            ["26.3"]                      : ["fabric-api"],
        ]
    }

    def "getTargets should fail on a loader the index does not have"() {
        when:
        TargetIndex.parse(INDEX).getTargets("1.20.1", "26.3", ["rift"])

        then:
        def e = thrown(IllegalStateException)
        e.message.contains("Unknown loader 'rift'")
    }

    def "getBridgeArtifact should name the bridge of a loader jar, or none"() {
        expect:
        TargetIndex.parse(INDEX).getBridgeArtifact("open-pac-plugin-api", loader, minecraft) == expected

        where:
        loader     | minecraft | expected
        "fabric"   | "1.21.8"  | "open-pac-fabric-api"
        "quilt"    | "1.21.1"  | "open-pac-fabric-api"
        "neoforge" | "1.21.1"  | "open-pac-neoforge-api"
        "neoforge" | "1.21.8"  | null
        "forge"    | "1.21.1"  | null
    }

    def "getBridgeArtifact should fail on an integration the index does not have"() {
        when:
        TargetIndex.parse(INDEX).getBridgeArtifact("flan-plugin-api", "fabric", "1.21.1")

        then:
        def e = thrown(IllegalStateException)
        e.message.contains("Unknown integration 'flan-plugin-api'")
    }

    def "parse should refuse an index newer than it reads"() {
        when:
        TargetIndex.parse("""{"formatVersion": 2, "loaders": {}, "integrations": {}}""")

        then:
        thrown(IllegalStateException)
    }

    def "compareVersions should order Minecraft versions numerically"() {
        expect:
        Integer.signum(TargetIndex.compareVersions(a, b)) == expected

        where:
        a         | b         | expected
        "1.21.10" | "1.21.9"  | 1
        "1.21"    | "1.21.1"  | -1
        "26.1"    | "1.21.11" | 1
        "1.20"    | "1.20.0"  | 0
    }
}
