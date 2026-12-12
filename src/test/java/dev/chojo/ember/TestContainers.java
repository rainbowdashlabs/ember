/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember;

import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.Ports;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Starts test containers one at a time across every Gradle test fork.
 *
 * <p>The test tasks fork one JVM per two CPU cores, and each fork owns its own containers, so on a
 * many-core machine a dozen containers request a host port within the same moment. Rootless Docker
 * occasionally hands two of them the same port and fails the start with an internal server error;
 * because every fork then retries on the same schedule, {@code withStartupAttempts} exhausts its
 * retries and the whole test class dies in {@code initializationError}.
 *
 * <p>Holding an inter-process file lock for the duration of the start serialises only the container
 * creation. Tests still run in parallel afterwards, so two starts never overlap.
 *
 * <p>Serialising alone is not enough, because rootless Docker picks a free host port and binds it in
 * two steps and any outbound socket on the machine can take it in between. The reaper container that
 * Testcontainers starts once per fork lost that race far more often than the databases did, so it is
 * disabled for the test tasks and the shutdown hook registered here stops the container instead.
 */
public final class TestContainers {
    /**
     * The PostgreSQL image every test database runs: the one the compose files and the installer
     * ship, so a test never passes against a server no installation has. Renovate updates it
     * together with those.
     *
     * <p>It is pulled through Google's mirror of Docker Hub, which carries no pull limit for the many
     * jobs of one build. The image is the same, so it stands in for {@code postgres} wherever
     * Testcontainers asks for that.
     */
    public static final DockerImageName POSTGRES_IMAGE =
            DockerImageName.parse("mirror.gcr.io/library/postgres:18-alpine").asCompatibleSubstituteFor("postgres");

    private static final Path LOCK_FILE =
            Path.of(System.getProperty("java.io.tmpdir"), "ember-testcontainer-start.lock");
    private static final Object JVM_LOCK = new Object();
    private static final String REMOTE_RUN_LABEL = "ember.remote.run";
    private static final Set<GenericContainer<?>> JOINED =
            Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<>()));

    private TestContainers() {}

    /**
     * Starts the container unless it is already running, letting no other fork start one meanwhile.
     *
     * @param container the container to start
     */
    public static void startExclusively(GenericContainer<?> container) {
        if (container.isRunning()) return;
        synchronized (JVM_LOCK) {
            if (container.isRunning()) return;
            joinRemoteRun(container);
            try (FileChannel channel =
                            FileChannel.open(LOCK_FILE, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                    FileLock ignored = channel.lock()) {
                container.start();
            } catch (IOException e) {
                container.start();
            }
            Runtime.getRuntime().addShutdownHook(new Thread(container::stop));
        }
    }

    /**
     * Ties the container to the remote build it runs in, when it runs in one; a second call for the
     * same container does nothing.
     *
     * <p>A remote build runs in a resource slice that keeps part of the build host free. The containers
     * a test starts are created by the host's Docker daemon, not by the build container, so they are
     * placed under the cgroup parent named by {@code EMBER_CGROUP_PARENT}, or they would escape the
     * slice's limits. They carry the run's name from {@code EMBER_REMOTE_RUN} as a label, so the host
     * can remove them when the run is killed and the shutdown hook that stops them never runs. Their
     * ports are published on the host's loopback only, because a port Docker publishes on every
     * interface passes the host's firewall, and the build host is a server. Unset, as locally and in
     * CI, the container is left as it is.
     *
     * @param container the container to tie, before it is started
     */
    public static void joinRemoteRun(GenericContainer<?> container) {
        var run = System.getenv("EMBER_REMOTE_RUN");
        if (run == null || run.isBlank() || !JOINED.add(container)) return;
        var parent = System.getenv("EMBER_CGROUP_PARENT");
        container.withLabel(REMOTE_RUN_LABEL, run);
        container.withCreateContainerCmdModifier(cmd -> {
            var hostConfig = cmd.getHostConfig();
            if (hostConfig == null) return;
            if (parent != null && !parent.isBlank()) hostConfig.withCgroupParent(parent);
            var exposed = cmd.getExposedPorts();
            if (exposed == null || exposed.length == 0) return;
            var bindings = new Ports();
            for (ExposedPort port : exposed) bindings.bind(port, Ports.Binding.bindIp("127.0.0.1"));
            hostConfig.withPortBindings(bindings);
        });
    }
}
