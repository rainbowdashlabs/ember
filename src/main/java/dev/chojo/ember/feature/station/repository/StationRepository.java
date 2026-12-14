/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.station.repository;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.cluster.entity.StationKind;
import dev.chojo.ember.feature.knowledgebase.entity.PublicKbMode;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.entity.MovedAway;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.entity.ThemeFeel;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * Repository for station CRUD operations, logo management, and module settings.
 */
@Singleton
public class StationRepository {

    private static final String STATION_COLUMNS =
            "id, uid, name, timezone, locale, owner_member_id, default_theme, allow_user_theme, custom_theme_colors, default_feel, allow_user_feel, public_kb_mode, discovery_visibility, discovery_description, discovery_show_kb, public_calendar_enabled, landing_page_id, public_pages_enabled, public_slug, public_waitlist_enabled, public_blog_enabled, address_line, postal_code, city, country, latitude, longitude, setup_completed_at, station_kind, cluster_id, loss_note_required, pdf_hides_instance_url, nicknames_enabled";

    private final Cache<Integer, UUID> uidCache = Caffeine.newBuilder()
            .expireAfterAccess(5, TimeUnit.MINUTES)
            .maximumSize(1_000)
            .build();
    private final Cache<UUID, Integer> idCache = Caffeine.newBuilder()
            .expireAfterAccess(5, TimeUnit.MINUTES)
            .maximumSize(1_000)
            .build();
    private final Cache<Integer, Boolean> readOnlyCache = Caffeine.newBuilder()
            .expireAfterWrite(30, TimeUnit.SECONDS)
            .maximumSize(1_000)
            .build();

    /**
     * Resolves an internal station ID to its external UUID. Cached.
     *
     * @return the UUID, or {@code null} when there is no such station
     */
    public @Nullable UUID resolveUid(int stationId) {
        return uidCache.get(stationId, id -> query("SELECT uid FROM station WHERE id = :id;")
                .single(call().bind("id", id))
                .map(row -> row.get("uid", StandardValueConverter.UUID_STRING))
                .first()
                .orElse(null));
    }

    /**
     * Resolves the external UUID of a station the caller already knows exists, such as the station a
     * stored row belongs to.
     *
     * @return the UUID
     * @throws IllegalStateException when there is no such station
     */
    public UUID requireUid(int stationId) {
        UUID uid = resolveUid(stationId);
        if (uid == null) throw new IllegalStateException("No station with id " + stationId);
        return uid;
    }

    /**
     * Resolves an external UUID to its internal station ID. Cached.
     */
    public Optional<Integer> resolveId(UUID uid) {
        var cached = idCache.getIfPresent(uid);
        if (cached != null) return Optional.of(cached);
        return query("SELECT id FROM station WHERE uid = :uid::UUID;")
                .single(call().bind("uid", uid, StandardValueConverter.UUID_STRING))
                .map(row -> row.getInt("id"))
                .first()
                .map(id -> {
                    idCache.put(uid, id);
                    uidCache.put(id, uid);
                    return id;
                });
    }

    /**
     * Invalidates the UID cache for a station (on create/delete).
     */
    /**
     * Forgets every station identity this repository has cached.
     *
     * <p>For the one moment the whole table goes away underneath it: the demo wipe re-creates the schema
     * and seeds it again, and the row that comes back with id 5 is a different station from the one that
     * had it before. A cached identity outliving the wipe is not stale in the ordinary sense, it is wrong,
     * and it is written into whatever is built during seeding.
     */
    public void invalidateIdentityCaches() {
        uidCache.invalidateAll();
        idCache.invalidateAll();
    }

    public void invalidateUidCache(int stationId) {
        var uid = uidCache.getIfPresent(stationId);
        uidCache.invalidate(stationId);
        if (uid != null) idCache.invalidate(uid);
    }

    /**
     * Finds a station by its ID.
     *
     * @param id the station ID
     * @return the station, or empty if not found
     */
    public Optional<Station> findById(int id) {
        return SqlSupport.findById("station", STATION_COLUMNS, id, Station.map());
    }

    /**
     * Finds a station by its external UUID.
     *
     * @param uid the station UUID
     * @return the station, or empty if not found
     */
    public Optional<Station> findByUid(UUID uid) {
        return query("SELECT %s FROM station WHERE uid = :uid::UUID;", STATION_COLUMNS)
                .single(call().bind("uid", uid, StandardValueConverter.UUID_STRING))
                .map(Station.map())
                .first();
    }

    /**
     * Finds a station that runs on this installation by its external UUID.
     *
     * <p>A station that moved to another installation leaves a read-only copy here under the same
     * uid. That copy is still the station its managers open here, which {@link #findByUid(UUID)}
     * answers, but it is not where the station runs: a partner, a loan or a federation request that
     * names the uid means the station at its new address.
     *
     * @param uid the station UUID
     * @return the station, or empty when none runs here under that uid
     */
    public Optional<Station> findHereByUid(UUID uid) {
        return query("SELECT %s FROM station WHERE uid = :uid::UUID AND moved_away_at IS NULL;", STATION_COLUMNS)
                .single(call().bind("uid", uid, StandardValueConverter.UUID_STRING))
                .map(Station.map())
                .first();
    }

    /**
     * Whether a station is only the copy left here when it moved to another installation, and where to.
     *
     * @param stationId the station
     * @return the move, or empty when the station runs here
     */
    public Optional<MovedAway> movedAway(int stationId) {
        return query("SELECT moved_away_at, moved_to FROM station WHERE id = :id AND moved_away_at IS NOT NULL;")
                .single(call().bind("id", stationId))
                .map(row -> new MovedAway(row.get("moved_away_at", INSTANT_TIMESTAMP), row.getString("moved_to")))
                .first();
    }

    /**
     * Records that a station finished moving to another installation, leaving its copy here behind.
     *
     * @param stationId the station that moved
     * @param movedTo   the address of the installation it moved to, or {@code null} where none is known
     * @return {@code true} when the station was marked
     */
    public boolean markMovedAway(int stationId, @Nullable String movedTo) {
        return query("""
                UPDATE station
                SET moved_away_at = coalesce(moved_away_at, now()),
                    moved_to      = :moved_to
                WHERE id = :id;""")
                .single(call().bind("id", stationId).bind("moved_to", movedTo))
                .update()
                .changed();
    }

    /**
     * Finds a station by its public slug.
     */
    public Optional<Station> findBySlug(String slug) {
        return query("SELECT %s FROM station WHERE public_slug = :slug;", STATION_COLUMNS)
                .single(call().bind("slug", slug))
                .map(Station.map())
                .first();
    }

    /**
     * Finds a station by what a public address names it with.
     *
     * <p>Either its uid or the readable name it may have been given: the two are distinguished by
     * whether the text parses as a uid, and a public address may carry whichever of them the link
     * was built from.
     */
    public Optional<Station> findByAddress(String address) {
        return parseUid(address).map(this::findByUid).orElseGet(() -> findBySlug(address));
    }

    /**
     * The internal id behind a public address, taking the cached lookup where the address is a uid.
     */
    public Optional<Integer> resolveAddressedId(String address) {
        return parseUid(address).map(this::resolveId).orElseGet(() -> findBySlug(address)
                .map(Station::id));
    }

    private static Optional<UUID> parseUid(String address) {
        try {
            return Optional.of(UUID.fromString(address));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * Updates the public slug for a station.
     */
    public void updatePublicSlug(int id, @Nullable String slug) {
        query("UPDATE station SET public_slug = :slug WHERE id = :id;")
                .single(call().bind("slug", slug).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Retrieves all stations.
     *
     * @return a list of all stations
     */
    public List<Station> findAll() {
        return query("SELECT %s FROM station ORDER BY id;", STATION_COLUMNS)
                .single()
                .map(Station.map())
                .all();
    }

    /**
     * Creates a new station with the given name.
     *
     * @param name the station name
     * @return the created station
     */
    public Station create(String name) {
        return SqlSupport.insertReturning(
                "INSERT INTO station(name) VALUES(:name) RETURNING %s;",
                call().bind("name", name), Station.map(), STATION_COLUMNS);
    }

    public Station create(String name, UUID uid) {
        return SqlSupport.insertReturning(
                "INSERT INTO station(name, uid) VALUES(:name, :uid::UUID) RETURNING %s;",
                call().bind("name", name).bind("uid", uid, StandardValueConverter.UUID_STRING),
                Station.map(),
                STATION_COLUMNS);
    }

    /**
     * Creates a new station that starts with the given discovery visibility. The variants without one
     * leave the station unlisted, which is what an imported or transferred station needs until its own
     * setting has been applied.
     *
     * @param name       the station name
     * @param visibility where the station is listed from the start
     * @return the created station
     */
    public Station create(String name, DiscoveryVisibility visibility) {
        return SqlSupport.insertReturning(
                "INSERT INTO station(name, discovery_visibility) VALUES(:name, :visibility) RETURNING %s;",
                call().bind("name", name).bind("visibility", visibility), Station.map(), STATION_COLUMNS);
    }

    /**
     * {@link #create(String, DiscoveryVisibility)} with a fixed identifier.
     *
     * @param name       the station name
     * @param uid        the station's identifier
     * @param visibility where the station is listed from the start
     * @return the created station
     */
    public Station create(String name, UUID uid, DiscoveryVisibility visibility) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO station(name, uid, discovery_visibility)
                VALUES(:name, :uid::UUID, :visibility)
                RETURNING %s;""",
                call().bind("name", name)
                        .bind("uid", uid, StandardValueConverter.UUID_STRING)
                        .bind("visibility", visibility),
                Station.map(),
                STATION_COLUMNS);
    }

    /**
     * Marks a station as the shell a cluster owns. It stays a real station row: what changes is that nobody
     * joins it and the user-facing listings leave it out.
     *
     * @param id the station ID
     * @return {@code true} if a row was updated
     */
    public boolean markAsClusterHome(int id) {
        return query("UPDATE station SET station_kind = :kind WHERE id = :id;")
                .single(call().bind("kind", StationKind.CLUSTER_HOME).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Puts a station under a cluster, or takes it back out when the cluster is {@code null}.
     *
     * <p>The row is the whole record of membership: there is no join table, because a station answers to at
     * most one cluster and the alternative would be a table whose only job is to enforce that.
     *
     * @param id        the station
     * @param clusterId the cluster it now answers to, or {@code null} to release it
     * @return {@code true} if a row was updated
     */
    public boolean setCluster(int id, @Nullable Integer clusterId) {
        return query("UPDATE station SET cluster_id = :cluster_id WHERE id = :id;")
                .single(call().bind("cluster_id", clusterId).bind("id", id))
                .update()
                .changed();
    }

    /**
     * The member stations of a cluster, without its home station.
     *
     * @param clusterId the cluster
     * @return the stations that answer to it
     */
    public List<Station> findByCluster(int clusterId) {
        return query("""
                SELECT %s FROM station
                WHERE cluster_id = :cluster_id AND station_kind = :kind
                ORDER BY name;""", STATION_COLUMNS)
                .single(call().bind("cluster_id", clusterId).bind("kind", StationKind.REGULAR))
                .map(Station.map())
                .all();
    }

    /**
     * The stations somebody can actually join, which is what every user-facing listing wants. {@code findAll}
     * keeps its wider meaning for the storage jobs, whose files are real either way.
     *
     * <p>Ordered the way {@code findAll} is, because this replaced it in every user-facing caller and the
     * order was load-bearing: sorting by name instead moved the station the demo is about out of first
     * place, and everything that assumes "the first station with somebody who runs it" quietly went elsewhere.
     *
     * @return every station that is not a cluster's home
     */
    public List<Station> findAllRegular() {
        return query("""
                SELECT %s FROM station WHERE station_kind = :kind ORDER BY id;""", STATION_COLUMNS)
                .single(call().bind("kind", StationKind.REGULAR))
                .map(Station.map())
                .all();
    }

    /**
     * Updates the name of a station.
     *
     * @param id   the station ID
     * @param name the new name
     * @return {@code true} if a row was updated
     */
    public boolean update(int id, String name) {
        return query("UPDATE station SET name = :name WHERE id = :id;")
                .single(call().bind("name", name).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Updates the timezone of a station.
     *
     * @param id       the station ID
     * @param timezone the IANA timezone identifier
     * @return {@code true} if a row was updated
     */
    public boolean updateTimezone(int id, String timezone) {
        return query("UPDATE station SET timezone = :timezone WHERE id = :id;")
                .single(call().bind("timezone", timezone).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Updates the locale of a station.
     *
     * @param id     the station ID
     * @param locale the locale string (e.g., "de-DE")
     * @return {@code true} if a row was updated
     */
    public boolean updateLocale(int id, String locale) {
        return query("UPDATE station SET locale = :locale WHERE id = :id;")
                .single(call().bind("locale", locale).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Sets how the station's wiki is open to the public. A mode other than off is also kept as the one the wiki goes
     * back to when its built-in public page is shown again after being hidden, whoever set it and from where, so
     * showing it never opens more than was open last.
     */
    public boolean updatePublicKbMode(int id, PublicKbMode mode) {
        return query("""
                WITH kept AS (
                    INSERT INTO station_public_section(station_id, section, restore_value)
                    SELECT id, 'KNOWLEDGE_BASE', :mode::TEXT FROM station WHERE id = :id AND :mode::TEXT <> 'OFF'
                    ON CONFLICT (station_id, section) DO UPDATE SET restore_value = EXCLUDED.restore_value
                    RETURNING station_id)
                UPDATE station SET public_kb_mode = :mode WHERE id = :id;""")
                .single(call().bind("mode", mode).bind("id", id))
                .update()
                .changed();
    }

    public boolean updateLossNoteRequired(int id, boolean required) {
        return query("UPDATE station SET loss_note_required = :required WHERE id = :id;")
                .single(call().bind("required", required).bind("id", id))
                .update()
                .changed();
    }

    public boolean updatePdfHidesInstanceUrl(int id, boolean hides) {
        return query("UPDATE station SET pdf_hides_instance_url = :hides WHERE id = :id;")
                .single(call().bind("hides", hides).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Switches whether this station reads the names its members are called by.
     *
     * <p>Switched off, every nickname stays where it is and none is read, so switching it back on
     * gives everybody their name back rather than asking them to type it again.
     */
    public boolean updateNicknamesEnabled(int id, boolean enabled) {
        return query("UPDATE station SET nicknames_enabled = :enabled WHERE id = :id;")
                .single(call().bind("enabled", enabled).bind("id", id))
                .update()
                .changed();
    }

    public boolean updatePublicCalendarEnabled(int id, boolean enabled) {
        return query("UPDATE station SET public_calendar_enabled = :enabled WHERE id = :id;")
                .single(call().bind("enabled", enabled).bind("id", id))
                .update()
                .changed();
    }

    public void updatePublicPagesEnabled(int id, boolean enabled) {
        query("UPDATE station SET public_pages_enabled = :enabled WHERE id = :id;")
                .single(call().bind("enabled", enabled).bind("id", id))
                .update()
                .changed();
    }

    public void updatePublicWaitlistEnabled(int id, boolean enabled) {
        query("UPDATE station SET public_waitlist_enabled = :enabled WHERE id = :id;")
                .single(call().bind("enabled", enabled).bind("id", id))
                .update()
                .changed();
    }

    public void updatePublicBlogEnabled(int id, boolean enabled) {
        query("UPDATE station SET public_blog_enabled = :enabled WHERE id = :id;")
                .single(call().bind("enabled", enabled).bind("id", id))
                .update()
                .changed();
    }

    /**
     * Writes the opt-in geolocation block. All fields nullable; clearing them removes the
     * station from the discovery map and lending-distance results.
     */
    public void updateLocation(
            int id,
            @Nullable String addressLine,
            @Nullable String postalCode,
            @Nullable String city,
            @Nullable String country,
            @Nullable BigDecimal latitude,
            @Nullable BigDecimal longitude) {
        query("""
                UPDATE station
                SET address_line = :address_line,
                    postal_code  = :postal_code,
                    city         = :city,
                    country      = :country,
                    latitude     = :latitude,
                    longitude    = :longitude
                WHERE id = :id;""")
                .single(call().bind("address_line", addressLine)
                        .bind("postal_code", postalCode)
                        .bind("city", city)
                        .bind("country", country)
                        .bind("latitude", latitude)
                        .bind("longitude", longitude)
                        .bind("id", id))
                .update()
                .changed();
    }

    /**
     * Returns station id + distance pairs for stations within the given radius of the
     * origin, sorted ascending. Honors the partial coordinate index via a bounding-box
     * pre-filter; calls {@code haversine_km} for the precise distance.
     */
    public List<StationDistance> findStationsWithinRadius(BigDecimal originLat, BigDecimal originLon, double radiusKm) {
        return query("""
                WITH bbox AS (
                    SELECT :lat::NUMERIC AS lat0,
                           :lon::NUMERIC AS lon0,
                           :lat::NUMERIC - (:radius_km::NUMERIC / 111.0) AS min_lat,
                           :lat::NUMERIC + (:radius_km::NUMERIC / 111.0) AS max_lat,
                           :lon::NUMERIC - (:radius_km::NUMERIC / (111.0 * cos(radians(:lat::NUMERIC)))) AS min_lon,
                           :lon::NUMERIC + (:radius_km::NUMERIC / (111.0 * cos(radians(:lat::NUMERIC)))) AS max_lon
                ), candidates AS (
                    SELECT s.id,
                           haversine_km(bbox.lat0, bbox.lon0, s.latitude, s.longitude) AS distance_km
                    FROM station s, bbox
                    WHERE s.latitude  IS NOT NULL
                      AND s.longitude IS NOT NULL
                      AND s.latitude  BETWEEN bbox.min_lat AND bbox.max_lat
                      AND s.longitude BETWEEN bbox.min_lon AND bbox.max_lon
                )
                SELECT id, distance_km
                FROM candidates
                WHERE distance_km <= :radius_km::NUMERIC
                ORDER BY distance_km;""")
                .single(call().bind("lat", originLat).bind("lon", originLon).bind("radius_km", radiusKm))
                .map(row -> new StationDistance(row.getInt("id"), row.getDouble("distance_km")))
                .all();
    }

    public void updateThemeSettings(
            int id,
            String defaultTheme,
            boolean allowUserTheme,
            String customThemeColors,
            ThemeFeel defaultFeel,
            boolean allowUserFeel) {
        query("""
                UPDATE station
                SET
                    default_theme       = :default_theme,
                    allow_user_theme    = :allow_user_theme,
                    custom_theme_colors = :custom_theme_colors::JSONB,
                    default_feel        = :default_feel,
                    allow_user_feel     = :allow_user_feel
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("default_theme", defaultTheme)
                        .bind("allow_user_theme", allowUserTheme)
                        .bind("custom_theme_colors", customThemeColors)
                        .bind("default_feel", defaultFeel)
                        .bind("allow_user_feel", allowUserFeel))
                .update();
    }

    /**
     * Sets the owner of a station.
     *
     * @param stationId     the station ID
     * @param ownerMemberId the member ID of the new owner, or {@code null} to clear ownership
     * @return {@code true} if a row was updated
     */
    public boolean setOwner(int stationId, Integer ownerMemberId) {
        return query("UPDATE station SET owner_member_id = :owner WHERE id = :id;")
                .single(call().bind("owner", ownerMemberId).bind("id", stationId))
                .update()
                .changed();
    }

    /**
     * Deletes a station by its ID.
     *
     * @param id the station ID
     * @return {@code true} if a row was deleted
     */
    public boolean delete(int id) {
        boolean removed = SqlSupport.deleteById("station", id);
        if (removed) {
            sweepOrphanedAccounts();
        }
        return removed;
    }

    /**
     * Deletes accounts that are no longer connected to any station member and are not instance
     * authorities. Runs after a station is removed so that accounts which only existed because of
     * that station (typically blank-email applicants carried in through the waitlist or a
     * cross-instance transfer) are not left as ghost data. Administrators are always preserved
     * because they need to be able to administer the instance with no station of their own.
     *
     * <p>Also called once at startup so that accounts left behind by a failed transfer that
     * happened on an older build (where the on-delete sweep did not yet exist) get cleaned
     * up the next time the backend boots.
     */
    public void sweepOrphanedAccounts() {
        query("""
                DELETE FROM account
                 WHERE instance_user_type = 'USER'
                   AND id NOT IN (SELECT account_id FROM station_member WHERE account_id IS NOT NULL);""").single().delete();
    }

    /**
     * Returns the setup wizard completion timestamp for a station, or empty while the wizard has
     * not been finished yet.
     *
     * @param stationId the station ID
     * @return the timestamp at which an administrator marked setup complete, or empty if still pending
     */
    /**
     * Whether a manager has saved the station's discovery settings at least once, and so decided how
     * it is listed rather than living with the setting it started with.
     *
     * @param stationId the station ID
     * @return {@code true} once the settings have been saved
     */
    public boolean isDiscoveryReviewed(int stationId) {
        return query("SELECT discovery_reviewed_at IS NOT NULL AS reviewed FROM station WHERE id = :id;")
                .single(call().bind("id", stationId))
                .map(row -> row.getBoolean("reviewed"))
                .first()
                .orElse(false);
    }

    public Optional<Instant> findSetupCompletedAt(int stationId) {
        return query("SELECT setup_completed_at FROM station WHERE id = :id;")
                .single(call().bind("id", stationId))
                .map(row -> row.get("setup_completed_at", INSTANT_TIMESTAMP))
                .first();
    }

    /**
     * Marks the station setup wizard as complete by stamping {@code setup_completed_at = now()}.
     * Only updates rows where the column is still {@code NULL}, so calling twice does not overwrite
     * the first completion timestamp.
     *
     * @param stationId the station ID
     * @return {@code true} if a row was updated by this call, {@code false} if setup was already
     *         marked complete previously (or no station matched)
     */
    public boolean markSetupComplete(int stationId) {
        return query("""
                UPDATE station
                SET setup_completed_at = now()
                WHERE id = :id
                  AND setup_completed_at IS NULL;
                """).single(call().bind("id", stationId)).update().changed();
    }

    /**
     * Starts the station's wait for its manager afresh, for a manager just named. A station already set up
     * waits for nobody and is left alone.
     *
     * @param stationId the station
     * @return {@code true} when the station now waits from this moment
     */
    public boolean startWaiting(int stationId) {
        return query("""
                UPDATE station
                SET waiting_since = now()
                WHERE id = :id
                  AND setup_completed_at IS NULL;""").single(call().bind("id", stationId)).update().changed();
    }

    /**
     * Starts the station's wait for its manager where it waited for nobody so far, such as a station whose
     * manager was given the role among its members rather than named for it. A station already waiting
     * keeps the start of its wait, and one that is set up is left alone.
     *
     * @param stationId the station
     * @return {@code true} when the station now waits from this moment
     */
    public boolean startWaitingIfIdle(int stationId) {
        return query("""
                UPDATE station
                SET waiting_since = now()
                WHERE id = :id
                  AND waiting_since IS NULL
                  AND setup_completed_at IS NULL;""").single(call().bind("id", stationId)).update().changed();
    }

    /**
     * Starts the wait of a station that arrived from another instance and still waits for its manager. The
     * moment it started waiting stays behind on the instance it came from, so it waits from its arrival,
     * and its automatic reminders count from there. Only a station that is not set up, does not wait
     * already and has a manager with an account is touched.
     *
     * @param stationId the imported station
     * @return {@code true} when the station now waits from this moment
     */
    public boolean startWaitingAfterImport(int stationId) {
        return query("""
                UPDATE station s
                SET waiting_since = now()
                WHERE s.id = :id
                  AND s.setup_completed_at IS NULL
                  AND s.waiting_since IS NULL
                  AND s.station_kind = :regular
                  AND EXISTS (
                      SELECT 1
                      FROM station_member sm
                      JOIN station_member_permission smp ON smp.member_id = sm.id
                      JOIN station_permission sp ON sp.id = smp.permission_id AND sp.name = :administrator
                      WHERE sm.station_id = s.id
                        AND sm.former = FALSE
                        AND sm.account_id IS NOT NULL);""")
                .single(call().bind("id", stationId)
                        .bind("regular", StationKind.REGULAR)
                        .bind("administrator", StationPermission.STATION_ADMINISTRATOR))
                .update()
                .changed();
    }

    /**
     * Retrieves the logo for a station.
     *
     * @param id the station ID
     * @return the logo data and content type, or empty if no logo is set
     */
    public Optional<StationLogo> findLogo(int id) {
        return query("SELECT logo, logo_content_type FROM station WHERE id = :id AND logo IS NOT NULL;")
                .single(call().bind("id", id))
                .map(row -> new StationLogo(row.getBytes("logo"), row.getString("logo_content_type")))
                .first();
    }

    /**
     * Updates the logo of a station.
     *
     * @param id          the station ID
     * @param logo        the logo image data
     * @param contentType the MIME content type of the logo
     * @return {@code true} if a row was updated
     */
    public boolean updateLogo(int id, byte[] logo, String contentType) {
        return query("UPDATE station SET logo = :logo, logo_content_type = :content_type WHERE id = :id;")
                .single(call().bind("logo", logo)
                        .bind("content_type", contentType)
                        .bind("id", id))
                .update()
                .changed();
    }

    /**
     * Removes the logo from a station.
     *
     * @param id the station ID
     * @return {@code true} if a row was updated
     */
    public boolean deleteLogo(int id) {
        return query("UPDATE station SET logo = NULL, logo_content_type = NULL WHERE id = :id;")
                .single(call().bind("id", id))
                .update()
                .changed();
    }

    /**
     * Retrieves the set of disabled module names for a station.
     *
     * @param stationId the station ID
     * @return an immutable set of disabled module names
     */
    public Set<StationModule> findDisabledModules(int stationId) {
        return Set.copyOf(query("SELECT module FROM station_disabled_module WHERE station_id = :station_id;")
                .single(call().bind("station_id", stationId))
                .map(row -> row.getEnum("module", StationModule.class))
                .all());
    }

    /**
     * Replaces all disabled modules for a station with the given set.
     */
    public void setDisabledModules(int stationId, Set<StationModule> modules) {
        query("DELETE FROM station_disabled_module WHERE station_id = :station_id;")
                .single(call().bind("station_id", stationId))
                .delete();
        for (StationModule module : modules) {
            query("""
                    INSERT
                    INTO
                        station_disabled_module(station_id, module)
                    VALUES
                        (:station_id, :module)
                    ON CONFLICT DO NOTHING;""")
                    .single(call().bind("station_id", stationId).bind("module", module))
                    .insert();
        }
    }

    /**
     * Switches one module of a station off or on, leaving every other module as it is. Two managers
     * switching different modules at once both keep their change, which replacing the whole list
     * from what each of them last read did not.
     *
     * @param stationId the station
     * @param module    the module
     * @param disabled  whether the station switches it off
     * @return {@code true} when the module was switched, {@code false} when it already was as asked
     */
    public boolean setModuleDisabled(int stationId, StationModule module, boolean disabled) {
        if (disabled) {
            return query("""
                    INSERT INTO station_disabled_module(station_id, module) VALUES (:station_id, :module)
                    ON CONFLICT DO NOTHING;""")
                    .single(call().bind("station_id", stationId).bind("module", module))
                    .insert()
                    .changed();
        }
        return query("DELETE FROM station_disabled_module WHERE station_id = :station_id AND module = :module;")
                .single(call().bind("station_id", stationId).bind("module", module))
                .delete()
                .changed();
    }

    /**
     * Switches off what a new station starts without, {@link StationModule#offWhenCreated()}, and leaves every
     * other module as it is.
     *
     * @param stationId the station just created
     */
    public void switchOffForNewStation(int stationId) {
        for (StationModule module : StationModule.offWhenCreated()) {
            setModuleDisabled(stationId, module, true);
        }
    }

    /**
     * Updates the UUID of a station (used during import to preserve the original UUID).
     */
    public void updateUid(int id, UUID uid) {
        query("UPDATE station SET uid = :uid::UUID WHERE id = :id;")
                .single(call().bind("uid", uid, StandardValueConverter.UUID_STRING)
                        .bind("id", id))
                .update();
    }

    /**
     * Updates the discovery settings for a station.
     */
    public boolean updateDiscoverySettings(int id, DiscoveryVisibility visibility, String description, boolean showKb) {
        return query("""
                UPDATE station
                SET
                    discovery_visibility  = :visibility,
                    discovery_description = :description,
                    discovery_show_kb     = :show_kb,
                    discovery_reviewed_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("visibility", visibility)
                        .bind("description", description)
                        .bind("show_kb", showKb))
                .update()
                .changed();
    }

    /**
     * Finds all stations visible to the given visibility levels, excluding the given station.
     */
    public List<Station> findWithPublicContent(int excludeStationId) {
        return query("""
                SELECT
                    %s
                FROM
                    station
                WHERE id != :exclude_id
                  AND ( public_calendar_enabled OR public_kb_mode != 'OFF' OR public_pages_enabled )
                ORDER BY name;""", STATION_COLUMNS)
                .single(call().bind("exclude_id", excludeStationId))
                .map(Station.map())
                .all();
    }

    /**
     * The stations that may appear as a card of their own in discovery. A cluster's home station is not one:
     * it contributes its name to its member stations' cards instead of standing next to them.
     */
    public List<Station> findDiscoverable(int excludeStationId, DiscoveryVisibility visA, DiscoveryVisibility visB) {
        return query("""
                SELECT
                    %s
                FROM
                    station
                WHERE id != :exclude_id
                  AND discovery_visibility IN (:vis_a, :vis_b)
                  AND station_kind = 'REGULAR'
                ORDER BY name;""", STATION_COLUMNS)
                .single(call().bind("exclude_id", excludeStationId)
                        .bind("vis_a", visA)
                        .bind("vis_b", visB))
                .map(Station.map())
                .all();
    }

    /**
     * One station by its identifier, as long as it may appear as a card of its own in discovery under
     * one of the given visibilities: the same stations {@link #findDiscoverable} lists.
     *
     * @param uid  the station
     * @param visA one visibility that counts
     * @param visB the other visibility that counts
     * @return the station, or empty where it is not one discovery lists
     */
    public Optional<Station> findDiscoverableByUid(UUID uid, DiscoveryVisibility visA, DiscoveryVisibility visB) {
        return query("""
                SELECT
                    %s
                FROM
                    station
                WHERE uid = :uid::UUID
                  AND discovery_visibility IN (:vis_a, :vis_b)
                  AND station_kind = 'REGULAR';""", STATION_COLUMNS)
                .single(call().bind("uid", uid, StandardValueConverter.UUID_STRING)
                        .bind("vis_a", visA)
                        .bind("vis_b", visB))
                .map(Station.map())
                .first();
    }

    /**
     * Returns {@code true} when {@code station.read_only_for_transfer} is set, meaning the
     * source operator has created a transfer token for this station and no fresh uploads must
     * land while the destination instance is pulling the data over. Cached for 30 seconds so
     * the per-upload check doesn't hit the database on every call; {@link #markReadOnlyForTransfer}
     * and {@link #clearReadOnlyForTransfer} actively invalidate so the flip is immediate.
     */
    public boolean isReadOnlyForTransfer(int stationId) {
        Boolean cached = readOnlyCache.getIfPresent(stationId);
        if (cached != null) return cached;
        boolean value = query("SELECT read_only_for_transfer FROM station WHERE id = :id;")
                .single(call().bind("id", stationId))
                .map(row -> row.getBoolean("read_only_for_transfer"))
                .first()
                .orElse(false);
        readOnlyCache.put(stationId, value);
        return value;
    }

    /**
     * Flips the flag on; invalidates the cache so the next read sees the change immediately.
     */
    public void markReadOnlyForTransfer(int stationId) {
        query("UPDATE station SET read_only_for_transfer = TRUE WHERE id = :id;")
                .single(call().bind("id", stationId))
                .update();
        readOnlyCache.invalidate(stationId);
    }

    /**
     * Clears the flag and invalidates the cache.
     */
    public void clearReadOnlyForTransfer(int stationId) {
        query("UPDATE station SET read_only_for_transfer = FALSE WHERE id = :id;")
                .single(call().bind("id", stationId))
                .update();
        readOnlyCache.invalidate(stationId);
    }

    /**
     * @param stationId  internal station id
     * @param distanceKm great-circle distance in km from the origin point
     */
    public record StationDistance(int stationId, double distanceKm) {}

    /**
     * Holds the binary data and content type of a station logo.
     *
     * @param data        the raw image bytes
     * @param contentType the MIME content type
     */
    public record StationLogo(byte[] data, String contentType) {}
}
