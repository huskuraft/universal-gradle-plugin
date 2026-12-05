package dev.huskuraft.universal.gradle

import com.github.jengelman.gradle.plugins.shadow.ShadowPlugin
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import dev.huskuraft.universal.gradle.targets.TargetIndex
import dev.huskuraft.universal.gradle.task.JarModificationTask
import dev.huskuraft.universal.gradle.task.modification.fabric.*
import dev.huskuraft.universal.gradle.task.modification.forge.ForgeAnnotationModification
import dev.huskuraft.universal.gradle.task.modification.forge.ForgeModTomlModification
import dev.huskuraft.universal.gradle.task.modification.neoforge.NeoForgeAnnotationModification
import dev.huskuraft.universal.gradle.task.modification.neoforge.NeoForgeModTomlModification
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaLibraryPlugin
import org.gradle.api.plugins.JavaPluginExtension

class UniversalPlugin implements Plugin<Project> {

    static String API_GROUP = "dev.huskuraft.universal"

    static String SHADOW_JAR_TASK = "shadowJar"
    static String TRANSFORM_JAR_TASK = "transformJar"

    static String SHADOW_JAR_MINECRAFT_TASK = "shadowModJar"
    static String TRANSFORM_JAR_MINECRAFT_TASK = "transformModJar"

    void apply(Project project) {
        project.pluginManager.apply(JavaLibraryPlugin.class)
        project.pluginManager.apply(ShadowPlugin.class)

        project.extensions.create('universal', UniversalExtension.class)

        project.afterEvaluate {
            setupProperties(project)

            registerTasks(project)

            setupTargets(project)
        }


    }

    private static Map<String, Object> API_MAP = ['fabric-api'  : Loader.FABRIC,
                                                  'quilt-api'   : Loader.QUILT,
                                                  'forge-api'   : Loader.FORGE,
                                                  'neoforge-api': Loader.NEOFORGE]


    private static Map<String, Object> API_NAME_MAP = ['fabric-api'  : 'Fabric',
                                                       'quilt-api'   : 'Quilt',
                                                       'forge-api'   : 'Forge',
                                                       'neoforge-api': 'NeoForge']

    private static void setupTargets(Project project) {
        def commonApiSet = project.configurations.named('implementation').get().dependencies.findAll {
            it.group == 'dev.huskuraft.universal' && it.name == 'common-api'
        }
        if (commonApiSet.isEmpty()) {
            throw new IllegalStateException("common-api not found in implementation")
        }
        if (commonApiSet.size() > 1) {
            throw new IllegalStateException("common-api found multiple times in implementation")
        }

        def commonApi = commonApiSet.iterator().next()

        def integrations = project.configurations.named('implementation').get().dependencies.findAll {
            it.group == 'dev.huskuraft.universal' && it.name.endsWith('-plugin-api')
        }
        def mismatch = integrations.find { it.version != commonApi.version }
        if (mismatch != null) {
            throw new IllegalStateException("${mismatch.name}:${mismatch.version} in implementation should match common-api:${commonApi.version}")
        }

        def extension = project.extensions.getByType(UniversalExtension.class)
        def targets = extension.targets.get()
        def targetIndex = targets.isEmpty() || !integrations.isEmpty() ? getTargetIndex(project, commonApi.version) : null
        if (targets.isEmpty()) {
            targets = targetIndex.getTargets(extension.minecraftFrom.getOrNull(), extension.minecraftTo.getOrNull(), extension.loaders.get())
        }

        if (targets.isEmpty()) {
            throw new IllegalStateException("No universal targets found in universal configuration")
        }

        targets.forEach { minecraft, apis ->
            apis.forEach { api ->
                setupTarget(project, getTargetName(minecraft, apis), minecraft.first, api, commonApi.version)
            }
            integrations.forEach { integration ->
                setupIntegration(project, getTargetName(minecraft, apis), minecraft.first, apis, integration.name, targetIndex, commonApi.version)
            }
        }
    }

    private static TargetIndex getTargetIndex(Project project, String apiVersion) {
        def dependency = project.dependencies.create("dev.huskuraft.universal:common-api:${apiVersion}:targets@json")
        return TargetIndex.parse(project.configurations.detachedConfiguration(dependency).singleFile.text)
    }

    private static void setupIntegration(Project project, String targetName, String minecraftId, List<String> apis, String integration, TargetIndex targetIndex, String apiVersion) {
        def deps = ["dev.huskuraft.universal:${integration}:${apiVersion}" as String]
        apis.collect { targetIndex.getBridgeArtifact(integration, it - '-api', minecraftId) }.findAll().unique().forEach { bridge ->
            deps.add("dev.huskuraft.universal:${bridge}:${apiVersion}:${minecraftId}" as String)
        }

        def shadowJarTargetTask = project.tasks.named("shadow" + targetName + "ModJar", ShadowJar.class).get()
        deps.forEach { dep ->
            project.dependencies.add(targetName.uncapitalize() + "CompileOnly", dep)
            shadowJarTargetTask.dependencyFilter.include(shadowJarTargetTask.dependencyFilter.dependency(dep))
        }
    }

    private static void setupProperties(Project project) {
        def extension = project.extensions.getByType(UniversalExtension.class)

        ['mod.id'         : extension.id,
         'mod.name'       : extension.name,
         'mod.license'    : extension.license,
         'mod.environment': extension.environment,
         'mod.description': extension.description,].forEach { property, value ->
            if (!value.present) value.set(project.properties.get(property) as String)
            if (!value.present) throw new IllegalStateException("'${property}' in properties or '${property.replace("mod.", "")}' in universal configuration not found ")
        }

        if (!Environment.values().collectEntries { [it.name().toLowerCase(), it] }.containsKey(extension.environment.get())) {
            def property = 'mod.environment'
            throw new IllegalStateException("'${property}' in properties or '${property.replace("mod.", "")}' in universal configuration should be one of ${Environment.values().collect { it.name().toLowerCase() }.join(", ")}")
        }

        ['mod.primaryUrl': extension.primaryUrl,
         'mod.sourcesUrl': extension.sourcesUrl,
         'mod.supportUrl': extension.supportUrl,].forEach { property, value ->
            if (!value.present) value.set(new URI(project.properties.get(property) as String))
            if (!value.present) throw new IllegalStateException("'${property}' in properties or '${property.replace("mod.", "")}' in universal configuration not found ")
        }

        ['mod.authors': extension.authors,].forEach { property, value ->
            if (!value.present || value.get().isEmpty()) {
                def authorsString = project.properties.get(property) as String
                def authorsList = authorsString.split(",").collect { it.trim() }.findAll { !it.isEmpty() }
                value.set(authorsList)
            }
            if (!value.present || value.get().isEmpty()) throw new IllegalStateException("'${property}' in properties or '${property.replace("mod.", "")}' in universal configuration not found ")
        }

        extension.group.set(project.group as String)
        extension.version.set(project.version as String)

    }

    private static void registerTasks(Project project) {
        def shadowJarTarget = SHADOW_JAR_MINECRAFT_TASK
        def shadowJar = SHADOW_JAR_TASK
        def transformJarTarget = TRANSFORM_JAR_MINECRAFT_TASK
        def transformJar = TRANSFORM_JAR_TASK

        project.tasks.register(transformJarTarget, task -> {
            task.dependsOn(shadowJarTarget)
            task.group = 'build'
        })

        project.tasks.register(shadowJarTarget, ShadowJar.class, task -> {
        })

        project.tasks.named(shadowJar, ShadowJar.class, task -> {
            task.dependsOn('jar')
            task.archiveClassifier.set("")
            task.mergeServiceFiles()
            task.dependencyFilter.exclude(task.dependencyFilter.dependency("com.google.code.findbugs:jsr305"))

            task.relocate(API_GROUP, project.group.toString())
        })

        project.tasks.named("build", build -> {
            build.dependsOn(transformJarTarget)
        })
    }

    private static void setupTarget(Project project, String targetName, String minecraftId, String api, String apiVersion) {
        def shadowJarMinecraft = SHADOW_JAR_MINECRAFT_TASK
        def transformJarMinecraft = TRANSFORM_JAR_MINECRAFT_TASK

        def configuration = targetName.uncapitalize() + "CompileOnly"
        def apiDep = "dev.huskuraft.universal:common-api:${apiVersion}"
        def targetDep = "dev.huskuraft.universal:${api}:${apiVersion}:${minecraftId}" as String

        def shadowJarMinecraftTarget = "shadow" + targetName + "ModJar"
        def transformJarMinecraftTarget = "transform" + targetName + "ModJar"

        def conf = project.configurations.maybeCreate(configuration)
        conf.canBeResolved = true
        conf.canBeConsumed = false
        conf.extendsFrom(project.configurations.named('compileOnly').get())

        project.dependencies.add(configuration, "${apiDep}")
        project.dependencies.add(configuration, "${targetDep}")

        def shadowJarTargetTaskNotCreated = project.tasks.findByName(shadowJarMinecraftTarget) == null
        def shadowJarTargetTask = project.tasks.maybeCreate(shadowJarMinecraftTarget, ShadowJar.class)
        if (shadowJarTargetTaskNotCreated) {
            shadowJarTargetTask.group = 'shadow'
            shadowJarTargetTask.archiveAppendix.set(minecraftId)
            shadowJarTargetTask.from(project.extensions.getByType(JavaPluginExtension).sourceSets.main.output)
            shadowJarTargetTask.configurations = [project.configurations.named(configuration).get()]

            shadowJarTargetTask.mergeServiceFiles()
            shadowJarTargetTask.relocate(API_GROUP, project.group.toString())
        }
        shadowJarTargetTask.dependencyFilter.include(shadowJarTargetTask.dependencyFilter.dependency(apiDep))
        shadowJarTargetTask.dependencyFilter.include(shadowJarTargetTask.dependencyFilter.dependency(targetDep))

        def transformJarTargetTaskNotCreated = project.tasks.findByName(transformJarMinecraftTarget) == null
        def transformJarTargetTask = project.tasks.maybeCreate(transformJarMinecraftTarget, JarModificationTask.class)
        if (transformJarTargetTaskNotCreated) {
            transformJarTargetTask.dependsOn(shadowJarMinecraftTarget)
            transformJarTargetTask.group = 'build'
            transformJarTargetTask.inputFile = shadowJarTargetTask.archiveFile
            transformJarTargetTask.outputFile = shadowJarTargetTask.archiveFile
        }

        def extension = project.extensions.getByType(UniversalExtension.class)
        def mod = createMod(extension)
        switch (API_MAP[api]) {
            case Loader.FABRIC:
                transformJarTargetTask.modification(new FabricModJsonPropertyModification(mod))

                transformJarTargetTask.modification(new FabricMixinsJsonPropertyModification(mod))
                transformJarTargetTask.modification(new FabricMixinsJsonRenameModification(mod))

                transformJarTargetTask.modification(new FabricRefmapJsonPropertyModification(mod))
                transformJarTargetTask.modification(new FabricRefmapJsonRenameModification(mod))

                transformJarTargetTask.modification(new FabricAccessWidenerRenameModification(mod))

                break
            case Loader.QUILT:
                break
            case Loader.FORGE:

                transformJarTargetTask.modification(new ForgeModTomlModification(mod))
                transformJarTargetTask.modification(new ForgeAnnotationModification(mod))
                break
            case Loader.NEOFORGE:

                transformJarTargetTask.modification(new NeoForgeModTomlModification(mod))
                transformJarTargetTask.modification(new NeoForgeAnnotationModification(mod))
                break

        }

        project.tasks.named(shadowJarMinecraft, task -> task.dependsOn(shadowJarMinecraftTarget))
        project.tasks.named(transformJarMinecraft, task -> task.dependsOn(transformJarMinecraftTarget))

        project.tasks.named("jar", task -> task.setEnabled(false))
    }

    static String getTargetName(List<String> minecraft, List<String> apis) {
        return minecraft.last.replace('.', '').replace('-', '').toUpperCase() + apis.collect { API_NAME_MAP[it] }.join('')
    }

    static Mod createMod(UniversalExtension extension) {
        return new Mod(
            extension.id.get(),
            extension.name.get(),
            extension.description.get(),
            extension.authors.get(),
            extension.license.get(),
            Environment.values().collectEntries { [it.name().toLowerCase(), it] }.get(extension.environment.get()) as Environment,
            extension.group.get(),
            extension.version.get(),
            extension.primaryUrl.get(),
            extension.sourcesUrl.get(),
            extension.supportUrl.get(),)
    }


}
