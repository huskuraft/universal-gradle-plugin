# Universal Gradle Plugin

[Universal Gradle Plugin]() is a gradle plugin for building multiplatform mods for Minecraft.

## Usage

To use the Universal Gradle Plugin, follow these steps:

1. Add the plugin to your `build.gradle` file.

```groovy
plugins {
    id 'dev.huskuraft.universal' version '0.1.0'
}
```

2. Add common library using `implementation` to your dependencies.

```groovy
dependencies {
    implementation 'dev.huskuraft.universal:common-api:0.1.0'
}
```

3. Add project and mod information to `universal {}` configuration or `gradle.properties` file.

Required properties:

```groovy
group = 'dev.huskuraft.universal'
version = '0.0.0'

universal {
    id = 'universal'
    name = 'Universal API'
    description = 'A library for building multiplatform minecraft mods.'
    authors = ['Huskcasaca']
    license = 'LGPLv3'
    environment = 'both'
    primaryUrl = uri('https://github.com/huskuraft/universal-api')
    sourcesUrl = uri('https://github.com/huskuraft/universal-api')
    supportUrl = uri('https://github.com/huskuraft/universal-api/issues')
}
```

```properties
group=dev.huskuraft.universal
version=0.0.0

mod.id=universal
mod.name=Universal API
mod.description=A library for building multiplatform minecraft mods.
mod.authors=Huskcasaca
mod.license=LGPLv3
mod.environment=both
mod.primaryUrl=https://github.com/huskuraft/universal-api
mod.sourcesUrl=https://github.com/huskuraft/universal-api
mod.supportUrl=https://github.com/huskuraft/universal-api/issues
```

4. That is all it takes to build for every Minecraft version and loader Universal API supports. The
plugin reads the targets index Universal API publishes next to `common-api`
(`common-api:<version>:targets@json`) and builds one jar per Universal API loader jar version, holding
every loader that has one there, as `build/libs/<mod>-<minecraft>-<version>.jar`. A new Universal API
version only needs a `common-api` bump.

To build fewer, narrow it in `universal {}` configuration; each line is optional.

```groovy
universal {
    minecraft from: '1.20.1', to: '1.21.1'          // both included
    loaders 'fabric', 'neoforge'
}
```

Targets can also be written out by hand. The first version of each key picks the jar of every API
(`fabric-api:<version>:1.21.1`), so list each Minecraft version in one key only.

```groovy
universal {
    targets = [
        ['1.20.1', '1.20']: ['fabric-api', 'quilt-api', 'forge-api'],
        ['1.21.1', '1.21']: ['fabric-api', 'quilt-api', 'forge-api', 'neoforge-api'],
    ]
}
```

5. Optionally add Universal API integrations as dependencies, at the same version as `common-api`.

```groovy
dependencies {
    implementation 'dev.huskuraft.universal:ftb-chunks-plugin-api:0.1.0'
    implementation 'dev.huskuraft.universal:open-pac-plugin-api:0.1.0'
}
```

Every jar carries the interfaces of each `*-plugin-api` dependency, with the integration's bridge for
each of its loaders that has one, as the targets index names them. The integrated mod stays optional:
without it the integration reads as absent.

## License

Universal Gradle Plugin is licensed under LGPLv3.
