/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import com.zaxxer.hikari.HikariDataSource;
import de.chojo.sadu.postgresql.databases.PostgreSql;
import de.chojo.sadu.updater.QueryReplacement;
import de.chojo.sadu.updater.SqlUpdater;
import dev.chojo.ember.auth.PasswordHasher;
import dev.chojo.ember.conf.file.elements.Database;
import dev.chojo.ember.conf.file.elements.Demo;
import dev.chojo.ember.feature.cluster.repository.ClusterRepository;
import dev.chojo.ember.feature.mail.service.MailSilence;
import dev.chojo.ember.feature.members.service.MemberLookupService;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.lifecycle.TaskSource;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Manages the demo environment: wipes and re-creates the schema, then runs every bound
 * {@link DemoSeeder} in ascending order band. Seeders inside one band run in parallel and the
 * run joins between bands, so a band only ever sees data produced by lower bands.
 *
 * <p>On start up only the bands that create the primary station's accounts run before the instance answers, together
 * with marking its setup as done, so it is possible to log in while the rest is still being seeded in the
 * background. Until that has finished the data is partial, and changing the roster meanwhile can make the rest of the
 * seed fail; the log shows when it is done. A full reset stops a background run after its current band instead of
 * waiting for it, so two runs never wipe and seed over each other.
 */
@Singleton
public class DemoService implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(DemoService.class);

    private final SchemaFingerprint fingerprint = SchemaFingerprint.ofThisDatabase();
    private final Demo demoConfig;
    private final Database databaseConfig;
    private final DataSource dataSource;
    private final PasswordHasher passwordHasher;
    private final Set<DemoSeeder> seeders;
    private final StationRepository stationRepository;
    private final ClusterRepository clusterRepository;
    private final StorageBackendResolver backendResolver;
    private final Provider<MemberNameResolver> memberNames;
    private final Provider<MemberLookupService> memberLookup;
    private final TaskScheduler taskScheduler;
    private volatile Instant lastActivity = Instant.now();
    private volatile boolean needsReset = false;
    private final Object seeding = new Object();
    private volatile CompletableFuture<Void> background = CompletableFuture.completedFuture(null);
    private volatile boolean abandoned = false;

    @Inject
    public DemoService(
            Demo demoConfig,
            Database databaseConfig,
            DataSource dataSource,
            PasswordHasher passwordHasher,
            Set<DemoSeeder> seeders,
            StationRepository stationRepository,
            ClusterRepository clusterRepository,
            StorageBackendResolver backendResolver,
            Provider<MemberNameResolver> memberNames,
            Provider<MemberLookupService> memberLookup,
            TaskScheduler taskScheduler) {
        this.memberNames = memberNames;
        this.memberLookup = memberLookup;
        this.taskScheduler = taskScheduler;
        this.demoConfig = demoConfig;
        this.databaseConfig = databaseConfig;
        this.dataSource = dataSource;
        this.passwordHasher = passwordHasher;
        this.seeders = seeders;
        this.stationRepository = stationRepository;
        this.clusterRepository = clusterRepository;
        this.backendResolver = backendResolver;
    }

    public boolean isEnabled() {
        return demoConfig.enabled() || demoConfig.dev();
    }

    public void initialize() {
        if (demoConfig.dev()) {
            if (!fingerprint.changed()) {
                log.info("Dev mode: schema unchanged, skipping seed.");
                return;
            }
            log.info("Dev mode: schema changed, re-seeding database...");
            seedAccountsFirst(fingerprint::record);
            return;
        }
        if (!demoConfig.enabled()) return;
        log.info("Demo mode enabled. Idle reset after {} minutes of inactivity", demoConfig.idleResetMinutes());
        seedAccountsFirst(() -> {});
    }

    /**
     * Wipes the data and seeds the bands that create the primary station's accounts, then seeds the rest on a thread
     * of its own, so the instance can start answering and people can log in meanwhile. Nothing falls over on the way:
     * a failure is logged and the instance goes on starting.
     *
     * @param afterAll what to do once every band is seeded
     */
    CompletableFuture<Void> seedAccountsFirst(Runnable afterAll) {
        synchronized (seeding) {
            DemoRunContext run;
            try {
                log.info("Demo: Wiping and seeding the primary station's accounts...");
                clearData();
                run = newRun();
                seedBands(
                        run,
                        seeder -> seeder.order() <= DemoSeeder.MEMBERS || seeder instanceof DemoSetupSeeder,
                        () -> false);
                log.info("Demo: The primary station's accounts are ready, logging in works while the rest is seeded");
                logLogins();
            } catch (Exception e) {
                log.error("Demo: Failed to seed the accounts", e);
                return background;
            }
            abandoned = false;
            background = CompletableFuture.runAsync(
                    () -> {
                        synchronized (seeding) {
                            try {
                                if (seedBands(run, seeder -> seeder.order() > DemoSeeder.MEMBERS, () -> abandoned)) {
                                    log.info("Demo: Seeding finished, the demo data is complete");
                                    afterAll.run();
                                } else {
                                    log.info("Demo: Background seeding stopped for a reset");
                                }
                            } catch (Exception e) {
                                log.error("Demo: Failed to seed the rest of the database", e);
                            }
                        }
                    },
                    taskScheduler.executor());
            return background;
        }
    }

    /**
     * Records an authenticated request. Resets the idle timer and marks the data as dirty.
     * Called from the API access handler on every authenticated request.
     */
    public void recordActivity() {
        lastActivity = Instant.now();
        needsReset = true;
    }

    /**
     * Throws away the schema, migrates it back and seeds it again.
     *
     * <p>Failure is raised rather than logged, because a caller that goes on regardless works against
     * a database that is neither the old one nor a seeded one. The end-to-end suite asks for this
     * before every run and takes the answer as its guarantee that the data is fresh: swallowed here,
     * a failed wipe reads to it as a clean start and every story after it fails somewhere else.
     * Callers that must not fall over, the idle timer, catch it themselves.
     */
    public void resetAndSeed() {
        abandoned = true;
        background.exceptionally(e -> null).join();
        synchronized (seeding) {
            log.info("Demo: Wiping and re-seeding database...");
            clearData();
            seedData();
            log.info("Demo: Database seeded successfully");
        }
    }

    private void clearData() {
        wipeDatabase();
        discardPooledPlans();
        invalidateCachesOfTheDiscardedData();
    }

    /**
     * Retires the pooled connections, because the statements they remember describe tables that no
     * longer exist.
     *
     * <p>A connection caches the plan for a statement it has run before, and the plan carries the
     * shape of the result. Dropping the schema and migrating it back gives the same statement a new
     * table to answer from, and the next call on an old connection fails with "cached plan must not
     * change result type". It is not deterministic, because it depends on which connection the pool
     * hands out, which is why it read as an occasional unexplained failure rather than as a bug.
     *
     * <p>Retiring is gentle: a connection in use is left to finish and dropped afterwards.
     */
    private void discardPooledPlans() {
        if (dataSource instanceof HikariDataSource pool) {
            pool.getHikariPoolMXBean().softEvictConnections();
        }
    }

    /**
     * Forgets what was remembered about the stations and associations just thrown away.
     *
     * <p>The identities are cached in memory, and so is every answer to "where does this station keep
     * its files". Station identifiers start again from the same numbers after a wipe, so a stale entry
     * hands the next station to hold a number the storage of the one that held it before, which reads
     * as a file vanishing on the first move somebody makes. Members are numbered again too, and their
     * names and identifiers are cached the same way: kept, they named the next member to get a number
     * after the one who held it before.
     */
    private void invalidateCachesOfTheDiscardedData() {
        stationRepository.invalidateIdentityCaches();
        clusterRepository.invalidateIdentityCache();
        backendResolver.invalidateAll();
        memberNames.get().forgetAll();
        memberLookup.get().invalidateAll();
    }

    private void checkIdleReset() {
        if (!demoConfig.enabled() || !needsReset) return;
        var idleMinutes = Duration.between(lastActivity, Instant.now()).toMinutes();
        if (idleMinutes >= demoConfig.idleResetMinutes()) {
            log.info("Demo: {} minutes idle, resetting data...", idleMinutes);
            needsReset = false;
            seedQuietly();
        }
    }

    /**
     * Seeds where nothing is waiting for an answer: the idle timer.
     *
     * <p>It may not fall over: a failure on the timer that escaped would take the schedule with it and no reset
     * would happen again until a restart.
     *
     * @return whether the data is now the seeded data
     */
    private boolean seedQuietly() {
        try {
            resetAndSeed();
            return true;
        } catch (Exception e) {
            log.error("Demo: Failed to seed database", e);
            return false;
        }
    }

    private void wipeDatabase() {
        String schema = databaseConfig.schema();
        query("DROP SCHEMA IF EXISTS " + schema + " CASCADE;").single().delete();
        query("CREATE SCHEMA " + schema + ";").single().insert();
        try {
            SqlUpdater.builder(dataSource, PostgreSql.get())
                    .setReplacements(new QueryReplacement("ember_schema", schema))
                    .setSchemas(schema)
                    .execute();
        } catch (Exception e) {
            throw new RuntimeException("Failed to re-run migrations after wipe", e);
        }
    }

    /**
     * Runs every seeder band in ascending order, joining after each band so the next one sees a
     * complete predecessor. The ordering comes from {@link DemoSeeder#order()} - never from the
     * iteration order of the injected set.
     */
    private void seedData() {
        seedBands(newRun(), seeder -> true, () -> false);
        logLogins();
    }

    private DemoRunContext newRun() {
        return new DemoRunContext(passwordHasher.hash(DemoSeeder.PASSWORD));
    }

    /**
     * Runs the seeders the filter takes, band by band in ascending order, joining after each band.
     *
     * @param stop asked between two bands; a run in the background stops there when a reset is waiting for it
     * @return whether every band ran, false where it was stopped
     */
    private boolean seedBands(DemoRunContext run, Predicate<DemoSeeder> takes, BooleanSupplier stop) {
        var bands = new TreeMap<>(seeders.stream().filter(takes).collect(Collectors.groupingBy(DemoSeeder::order)));
        for (var band : bands.entrySet()) {
            if (stop.getAsBoolean()) return false;
            List<CompletableFuture<Void>> tasks = band.getValue().stream()
                    .map(seeder -> CompletableFuture.runAsync(() -> seedLogged(seeder, run), taskScheduler.executor()))
                    .toList();
            CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new)).join();
        }
        return true;
    }

    private static void logLogins() {
        log.info("Demo: Created the user accounts (password: '{}')", DemoSeeder.PASSWORD);
        log.info("Demo: Admin login: admin@ember.local / {}", DemoSeeder.PASSWORD);
    }

    /**
     * Runs one seeder without the mail it would queue, and names it in the log when it fails. The failure travels on to the caller as it
     * is, but only its message reaches the answer of a reset, and a refusal such as "this piece is
     * already on another movement" alone does not show which of the seeders running side by side
     * raised it.
     */
    private static void seedLogged(DemoSeeder seeder, DemoRunContext run) {
        try {
            MailSilence.run(() -> seeder.seed(run));
        } catch (RuntimeException e) {
            log.error("Demo: Seeder {} failed", seeder.getClass().getSimpleName(), e);
            throw e;
        }
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask(
                "demo-idle-reset",
                Schedule.fixedRate(Duration.ofMinutes(1), Duration.ofMinutes(1)),
                this::checkIdleReset));
    }
}
