package dev.huskuraft.universal.gradle

import groovy.transform.Internal
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional

import javax.inject.Inject

abstract class UniversalExtension {

    private final ObjectFactory objectFactory

    @Internal
    abstract Property<String> getVersion()

    @Internal
    abstract Property<String> getGroup()

    @Input
    abstract MapProperty<List<String>, List<String>> getTargets()

    @Input
    @Optional
    abstract Property<String> getMinecraftFrom()

    @Input
    @Optional
    abstract Property<String> getMinecraftTo()

    @Input
    abstract ListProperty<String> getLoaders()

    @Input
    abstract Property<Boolean> getSplitTargets()

    @Input
    abstract Property<String> getId()

    @Input
    abstract Property<String> getName()

    @Input
    abstract Property<String> getDescription()

    @Input
    abstract ListProperty<String> getAuthors()

    @Input
    abstract Property<String> getLicense()

    @Input
    abstract Property<String> getEnvironment()

    @Input
    abstract Property<URI> getPrimaryUrl()

    @Input
    abstract Property<URI> getSourcesUrl()

    @Input
    abstract Property<URI> getSupportUrl()

    void splitTargets() {
        getSplitTargets().set(true)
    }

    void targets(Map<List<String>, List<String>> targets) {
        getTargets().set(targets)
    }

    void minecraft(Map<String, String> range) {
        getMinecraftFrom().set(range.from)
        getMinecraftTo().set(range.to)
    }

    void loaders(String... loaders) {
        getLoaders().addAll(loaders)
    }

    @Inject
    UniversalExtension(ObjectFactory objectFactory) {
        this.objectFactory = objectFactory
    }
}
