/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.notifications.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.DigestGroup;
import dev.chojo.ember.feature.notifications.entity.DigestItem;
import dev.chojo.ember.feature.notifications.entity.HiddenNotifications;
import dev.chojo.ember.feature.notifications.entity.LinkHome;
import dev.chojo.ember.feature.notifications.entity.Notification;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.Recipient;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.push.entity.PushKind;
import dev.chojo.ember.util.sql.PermissionHolderSql;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;
import static dev.chojo.ember.util.sql.SqlSupport.count;

/**
 * Repository for persisting and querying notifications, including acknowledgement and email digest tracking.
 *
 * <p>A station member's and a cluster member's notifications share the table and differ only in the
 * column naming their reader, so every read and write of a feed takes the {@link Recipient} and asks
 * the same statement of that column.
 */
@Singleton
public class NotificationRepository {
    private static final String NOTIFICATION_COLUMNS =
            "id, member_id, cluster_member_id, type, data, created_at, acknowledged_at";

    /**
     * Writes one notification to every reader the {@code wanted} statement names, with the reader's
     * column and that statement filled in. A reader with the same notification still unread is
     * skipped for {@link Delivery#ONCE_WHILE_UNREAD}, also when two requests write at once, through
     * the partial unique index on the reader column and the dedup key.
     *
     * <p>In the same statement, every notification written is queued as a push to each device its
     * reader's account allowed push on, where the reader wants this type pushed (the third
     * placeholder joins reader to account and shows it) and whose sign-in is still valid.
     * Notification and push are written together, so a restart in between cannot lose the push.
     */
    private static final String INSERT_FOR_READERS = """
            WITH wanted(reader_id) AS (%2$s),
            written AS (
                INSERT INTO notification (%1$s, type, data, dedup_key)
                SELECT w.reader_id, :type, :data::JSONB,
                       CASE WHEN :once THEN md5(:type::TEXT || :data::JSONB::TEXT) END
                FROM wanted w
                WHERE w.reader_id <> ALL(:excluded::INT[])
                  AND NOT (:once AND exists (
                        SELECT 1 FROM notification waiting
                        WHERE waiting.%1$s = w.reader_id AND waiting.acknowledged_at IS NULL
                          AND waiting.type = :type AND waiting.data = :data::JSONB))
                ON CONFLICT (%1$s, dedup_key)
                    WHERE acknowledged_at IS NULL AND dedup_key IS NOT NULL AND %1$s IS NOT NULL
                    DO NOTHING
                RETURNING id, %1$s AS reader_id),
            pushed AS (
                INSERT INTO push_outbox (subscription_id, kind, notification_id)
                SELECT device.id, :push_kind, written.id
                FROM written
                %3$s
                JOIN push_subscription device ON device.account_id = reader.account_id
                JOIN account_session signed_in ON signed_in.id = device.session_id AND signed_in.expires_at > now()
                RETURNING 1)
            SELECT reader_id FROM written;""";

    /** Joins a station member reading a notification to their account, where they want its type pushed. */
    private static final String STATION_PUSH = """
            JOIN station_member reader ON reader.id = written.reader_id
            AND NOT exists (
                SELECT 1 FROM user_notification_settings s
                WHERE s.member_id = reader.id AND s.notification_type = :type AND NOT s.push_enabled)""";

    /** Joins a cluster member reading a notification to their account, where they want pushes. */
    private static final String CLUSTER_PUSH = """
            JOIN cluster_member reader ON reader.id = written.reader_id AND reader.push_enabled""";

    private static final String STATION_READERS = """
            SELECT sm.id
            FROM (
                    SELECT unnest(:member_ids::INT[])
                UNION
                    SELECT sm.id FROM station_member sm
                    WHERE sm.station_id = :whole_station_id::INT
                UNION
                    SELECT sm.id FROM station_member sm
                    WHERE sm.station_id = :holders_station_id::INT AND (%s)
                UNION
                    SELECT mm.manager_id FROM member_manager mm
                    JOIN station_member ward ON ward.id = mm.managed_id AND NOT ward.former
                    WHERE mm.managed_id = ANY(:ward_ids::INT[])
            ) AS reached(member_id)
            JOIN station_member sm ON sm.id = reached.member_id AND NOT sm.former
            WHERE sm.station_id <> ALL(:off_station_ids::INT[])
              AND NOT exists (
                    SELECT 1 FROM user_notification_settings s
                    WHERE s.member_id = sm.id AND s.notification_type = :type AND NOT s.app_enabled)""".formatted(PermissionHolderSql.HOLDS_PERMISSION);

    /**
     * Leaves out the notifications a station's switched-off modules hide: their types, and the mentions
     * made on their pages.
     */
    private static final String VISIBLE = """
            AND NOT (type = ANY(:hidden_types::TEXT[])
                     OR (type = 'COMMENT_MENTION' AND data->'link'->>'route' = ANY(:hidden_routes::TEXT[])))""";

    private static final String CLUSTER_READERS = "SELECT cm.id FROM cluster_member cm WHERE cm.id = ANY(:ids::INT[])";

    /**
     * A notification as a push writes it: in the language of the station or association it belongs
     * to, with links that land there.
     *
     * @param notification the notification
     * @param locale       the station's language, for an association its home station's
     * @param home         where its links lead
     */
    public record PushNotification(Notification notification, String locale, LinkHome home) {}

    /**
     * A notification still unread, for its push. One already read in Ember is not pushed after the fact.
     *
     * @param id the notification
     * @return the notification with its language and home, empty when it is gone or read
     */
    public Optional<PushNotification> findUnreadForPush(int id) {
        return query("""
                SELECT n.id, n.member_id, n.cluster_member_id, n.type, n.data, n.created_at, n.acknowledged_at,
                       coalesce(st.locale, home.locale) AS locale,
                       CASE WHEN n.member_id IS NOT NULL THEN 'STATION' ELSE 'CLUSTER' END AS kind,
                       coalesce(st.uid, c.uid) AS home_uid
                FROM notification n
                LEFT JOIN station_member sm ON sm.id = n.member_id
                LEFT JOIN station st ON st.id = sm.station_id
                LEFT JOIN cluster_member cm ON cm.id = n.cluster_member_id
                LEFT JOIN cluster c ON c.id = cm.cluster_id
                LEFT JOIN station home ON home.id = c.home_station_id
                WHERE n.id = :id AND n.acknowledged_at IS NULL;""")
                .single(call().bind("id", id))
                .map(row -> new PushNotification(
                        Notification.map().map(row),
                        row.getString("locale"),
                        new LinkHome(row.getEnum("kind", DigestGroup.Kind.class), row.get("home_uid", UUID_STRING))))
                .first();
    }

    /**
     * Retrieves the unacknowledged notifications of a reader that are not hidden, newest first.
     *
     * @param recipient whose feed
     * @param hidden    what the reader's station hides
     * @return list of unacknowledged notifications
     */
    public List<Notification> findUnacknowledged(Recipient recipient, HiddenNotifications hidden) {
        var feed = Feed.of(recipient);
        return query("""
                SELECT %s FROM notification
                WHERE %s = :reader AND acknowledged_at IS NULL
                %s
                ORDER BY created_at DESC;""", NOTIFICATION_COLUMNS, feed.column(), VISIBLE)
                .single(hiding(call().bind("reader", feed.id()), hidden))
                .map(Notification.map())
                .all();
    }

    /**
     * Retrieves the most recent 50 notifications of a reader that are not hidden, read or not.
     *
     * @param recipient whose feed
     * @param hidden    what the reader's station hides
     * @return list of notifications
     */
    public List<Notification> findRecent(Recipient recipient, HiddenNotifications hidden) {
        var feed = Feed.of(recipient);
        return query("""
                SELECT %s FROM notification
                WHERE %s = :reader
                %s
                ORDER BY created_at DESC LIMIT 50;""", NOTIFICATION_COLUMNS, feed.column(), VISIBLE)
                .single(hiding(call().bind("reader", feed.id()), hidden))
                .map(Notification.map())
                .all();
    }

    /**
     * Returns the highest notification id and the most recent {@code created_at} for the given
     * member. Used to derive an ETag for the personal RSS/Atom feed without enumerating rows.
     *
     * @return a stamp where {@code id == 0} means the member has no notifications
     */
    public Stamp findMaxStamp(int memberId) {
        return query(
                        "SELECT coalesce(max(id), 0) AS max_id, max(created_at) AS max_at FROM notification WHERE member_id = :member_id;")
                .single(call().bind("member_id", memberId))
                .map(row -> {
                    Instant at = row.get("max_at", INSTANT_TIMESTAMP);
                    return new Stamp(row.getInt("max_id"), at != null ? at : Instant.EPOCH);
                })
                .first()
                .orElse(new Stamp(0, Instant.EPOCH));
    }

    /**
     * Counts the unacknowledged notifications of a reader that are not hidden.
     *
     * @param recipient whose feed
     * @param hidden    what the reader's station hides
     * @return count of unacknowledged notifications
     */
    public int countUnacknowledged(Recipient recipient, HiddenNotifications hidden) {
        var feed = Feed.of(recipient);
        return count("""
                SELECT count(*) AS cnt FROM notification
                WHERE %s = :reader AND acknowledged_at IS NULL
                %s;""", hiding(call().bind("reader", feed.id()), hidden), feed.column(), VISIBLE);
    }

    /**
     * Acknowledges a single notification by setting its acknowledged timestamp.
     *
     * @param recipient whose feed it must be in, so nobody acknowledges somebody else's
     * @param id        the notification ID
     * @return {@code true} if the notification was theirs and unread
     */
    public boolean acknowledge(Recipient recipient, int id) {
        var feed = Feed.of(recipient);
        return query("""
                UPDATE notification SET acknowledged_at = :now
                WHERE id = :id AND %s = :reader AND acknowledged_at IS NULL;""", feed.column())
                .single(call().bind("id", id).bind("reader", feed.id()).bind("now", Instant.now(), INSTANT_TIMESTAMP))
                .update()
                .changed();
    }

    /**
     * Acknowledges the unacknowledged notifications of a reader that are not hidden. The hidden ones stay
     * unread, so they are there to read once their module is back.
     *
     * @param recipient whose feed
     * @param hidden    what the reader's station hides
     * @return the number of notifications acknowledged
     */
    public int acknowledgeAll(Recipient recipient, HiddenNotifications hidden) {
        var feed = Feed.of(recipient);
        return query("""
                UPDATE notification SET acknowledged_at = :now
                WHERE %s = :reader AND acknowledged_at IS NULL
                %s;""", feed.column(), VISIBLE)
                .single(hiding(call().bind("reader", feed.id()), hidden).bind("now", Instant.now(), INSTANT_TIMESTAMP))
                .update()
                .rows();
    }

    /**
     * Deletes unacknowledged notifications of a given type that point at one particular entity,
     * for the case where the entity is still there and only the message has stopped being true.
     *
     * <p>Matching on the link rather than on the message text is what keeps a withdrawal to the one
     * thing it is about: two entities may well carry the same words, and an entity with nothing
     * written about it carries none at all, so a text fragment matches everything.
     *
     * <p>Read notifications stay: their reader has seen them and the link still leads somewhere.
     * Where the entity itself is gone, {@link #deleteAllPointingAt} is the one to use.
     *
     * @param type the notification type to match
     * @param link the link the notification must carry
     * @return the number of notifications deleted
     */
    public int deleteByTypeAndLink(NotificationType type, NotificationData.NotificationLink link) {
        return query("""
                DELETE FROM notification
                WHERE type = :type
                  AND data -> 'link' @> :link::JSONB
                  AND acknowledged_at IS NULL;""")
                .single(call().bind("type", type).bind("link", link.toJson()))
                .delete()
                .rows();
    }

    /**
     * Deletes every notification pointing at one entity, of whatever type and read or not, for the
     * case where the entity itself is gone.
     *
     * <p>A read notification is kept out of nothing here: the entity behind it no longer exists, so
     * tapping it in the feed lands on a page that is not there. Neither is the type asked for, since
     * everything written about a removed entity is a dead end alike.
     *
     * <p>A link that names only some of its route parameters reaches every notification whose link
     * carries at least those, which is how the reminders for one appointment are reached without
     * naming each of their dates.
     *
     * @param link the link the notification must carry
     * @return the number of notifications deleted
     */
    public int deleteAllPointingAt(NotificationData.NotificationLink link) {
        return query("""
                DELETE FROM notification
                WHERE data -> 'link' @> :link::JSONB;""").single(call().bind("link", link.toJson())).delete().rows();
    }

    /**
     * Deletes acknowledged notifications older than 30 days.
     */
    public void deleteOldAcknowledged() {
        query(
                        "DELETE FROM notification WHERE acknowledged_at IS NOT NULL AND acknowledged_at < now() - INTERVAL '30 days';")
                .single()
                .delete();
    }

    /**
     * Every unread notification not yet mailed, station members' and cluster members' alike, with the
     * group whose mail it goes out with, the account behind its reader and whether they want it by mail.
     *
     * <p>One statement for the whole sweep, so the digest costs the same whether ten people or a
     * thousand have something waiting. A station member wants a notification by mail when their mail
     * switch is on and the mail setting of its type is too; a cluster member has one switch for
     * everything. A notification read in the app before its mail went out is not mailed at all.
     *
     * <p>Each item also names the addresses of the member's guardians who have read the same
     * notification themselves, so a guardian is not mailed on a child's behalf what they already saw.
     *
     * @return the waiting notifications, grouped by station or cluster and by reader, oldest first
     */
    public List<DigestItem> findWaitingForDigest() {
        return query("""
                SELECT %s,
                       CASE WHEN n.member_id IS NOT NULL THEN 'STATION' ELSE 'CLUSTER' END AS group_kind,
                       coalesce(sm.station_id, cm.cluster_id) AS group_id,
                       coalesce(n.member_id, n.cluster_member_id) AS recipient_id,
                       coalesce(sm.account_id, cm.account_id) AS account_id,
                       CASE WHEN n.member_id IS NOT NULL
                            THEN coalesce(us.email_enabled, TRUE) AND coalesce(uns.email_enabled, TRUE)
                            ELSE cm.email_enabled END AS mail_wanted,
                       ARRAY(
                           SELECT lower(ga.email)
                           FROM member_manager mm
                           JOIN station_member g ON g.id = mm.manager_id
                           JOIN account ga ON ga.id = g.account_id
                           WHERE mm.managed_id = n.member_id
                             AND exists (
                                 SELECT 1 FROM notification seen
                                 WHERE seen.member_id = g.id AND seen.acknowledged_at IS NOT NULL
                                   AND seen.type = n.type AND seen.data = n.data)
                       ) AS read_by_guardians
                FROM notification n
                LEFT JOIN station_member sm ON sm.id = n.member_id
                LEFT JOIN user_settings us ON us.member_id = n.member_id
                LEFT JOIN user_notification_settings uns
                       ON uns.member_id = n.member_id AND uns.notification_type = n.type
                LEFT JOIN cluster_member cm ON cm.id = n.cluster_member_id
                WHERE n.emailed_at IS NULL AND n.acknowledged_at IS NULL
                ORDER BY group_kind DESC, group_id, recipient_id, n.created_at, n.id;""", SqlSupport.alias("n", NOTIFICATION_COLUMNS))
                .single()
                .map(row -> new DigestItem(
                        Notification.map().map(row),
                        new DigestGroup.Key(row.getEnum("group_kind", DigestGroup.Kind.class), row.getInt("group_id")),
                        row.getInt("recipient_id"),
                        row.getObject("account_id", Integer.class),
                        row.getBoolean("mail_wanted"),
                        Set.copyOf(List.of(
                                (String[]) row.getArray("read_by_guardians").getArray()))))
                .all();
    }

    /**
     * Marks one notification read where its reader belongs to the given account, whether as a
     * station member or as a cluster member. This is what opening a notification's link does, from
     * a mail, a feed or the app, wherever the reader happens to be signed in.
     *
     * @param accountId the account opening the notification
     * @param id        the notification
     * @return {@code true} if the notification was theirs and unread
     */
    public boolean acknowledgeForAccount(int accountId, int id) {
        return query("""
                UPDATE notification n SET acknowledged_at = :now
                WHERE n.id = :id AND n.acknowledged_at IS NULL
                  AND (exists (SELECT 1 FROM station_member sm WHERE sm.id = n.member_id AND sm.account_id = :account)
                       OR exists (SELECT 1 FROM cluster_member cm
                                  WHERE cm.id = n.cluster_member_id AND cm.account_id = :account));""")
                .single(call().bind("id", id).bind("account", accountId).bind("now", Instant.now(), INSTANT_TIMESTAMP))
                .update()
                .changed();
    }

    /**
     * Marks the given notifications as having been included in an email digest.
     *
     * @param ids the notification IDs to mark
     */
    public void markEmailed(List<Integer> ids) {
        if (ids.isEmpty()) return;
        query("UPDATE notification SET emailed_at = :now WHERE id = ANY(:ids::INT[]);")
                .single(call().bind("now", Instant.now(), INSTANT_TIMESTAMP).bind("ids", ids, PostgreSqlTypes.INTEGER))
                .update();
    }

    /**
     * Marks every notification not yet mailed as mailed, so no digest takes it.
     */
    public void markAllEmailed() {
        query("UPDATE notification SET emailed_at = :now WHERE emailed_at IS NULL;")
                .single(call().bind("now", Instant.now(), INSTANT_TIMESTAMP))
                .update();
    }

    /**
     * Writes one notification to every station member the audience reaches, in one statement.
     *
     * <p>The parts of the audience are united in the database, so a member reached twice is notified
     * once. Members who have left are dropped, as are the guardians of a ward who has left and
     * everybody who switched this type off in the app. With {@link Delivery#ONCE_WHILE_UNREAD} a
     * member who already has the same notification waiting is skipped, however that one was sent,
     * and the row carries a key that the partial unique index holds unique among a member's unread
     * rows, so the skip also holds when two requests write it at the same moment.
     *
     * @param audience who is meant
     * @param type     the notification category
     * @param data     the message data
     * @param delivery whether an identical unread notification suppresses this one
     * @return how many rows were written
     */
    public int insertForStation(
            StationAudience audience, NotificationType type, NotificationData data, Delivery delivery) {
        return insertForStation(audience, type, data, delivery, Set.of());
    }

    /**
     * Writes one notification per station member the audience reaches, leaving out the members of the
     * given stations, where the notification's module is switched off.
     *
     * @param audience    who is meant
     * @param type        the notification category
     * @param data        the message data
     * @param delivery    whether an identical unread notification suppresses this one
     * @param offStations the stations whose members are left out
     * @return how many rows were written
     */
    public int insertForStation(
            StationAudience audience,
            NotificationType type,
            NotificationData data,
            Delivery delivery,
            Collection<Integer> offStations) {
        var call = call().bind("member_ids", List.copyOf(audience.memberIds()), PostgreSqlTypes.INTEGER)
                .bind("off_station_ids", List.copyOf(offStations), PostgreSqlTypes.INTEGER)
                .bind("whole_station_id", audience.wholeStationId())
                .bind("holders_station_id", audience.holdersStationId())
                .bind("ward_ids", List.copyOf(audience.wardIds()), PostgreSqlTypes.INTEGER)
                .bind("excluded", List.copyOf(audience.excluded()), PostgreSqlTypes.INTEGER)
                .bind("type", type)
                .bind("data", data.toJson())
                .bind("once", delivery == Delivery.ONCE_WHILE_UNREAD);
        return insertFor(
                Feed.STATION_COLUMN,
                STATION_READERS,
                STATION_PUSH,
                PermissionHolderSql.bind(call, audience.permissions()));
    }

    /**
     * Writes one notification to each of the given cluster members, in one statement.
     *
     * <p>The cluster twin of {@link #insertForStation}. Cluster members have no per-type settings, so
     * nobody is left out for a preference.
     *
     * @param clusterMemberIds the cluster members meant
     * @param excluded         cluster members left out whatever else reaches them
     * @param type             the notification category
     * @param data             the message data
     * @param delivery         whether an identical unread notification suppresses this one
     * @return how many rows were written
     */
    public int insertForCluster(
            Collection<Integer> clusterMemberIds,
            Collection<Integer> excluded,
            NotificationType type,
            NotificationData data,
            Delivery delivery) {
        return insertFor(
                Feed.CLUSTER_COLUMN,
                CLUSTER_READERS,
                CLUSTER_PUSH,
                call().bind("ids", List.copyOf(clusterMemberIds), PostgreSqlTypes.INTEGER)
                        .bind("excluded", List.copyOf(excluded), PostgreSqlTypes.INTEGER)
                        .bind("type", type)
                        .bind("data", data.toJson())
                        .bind("once", delivery == Delivery.ONCE_WHILE_UNREAD));
    }

    private static int insertFor(String column, String readers, String push, Call call) {
        return query(INSERT_FOR_READERS, column, readers, push)
                .single(call.bind("push_kind", PushKind.NOTIFICATION))
                .map(row -> row.getInt(1))
                .all()
                .size();
    }

    /**
     * The stations an audience can reach a member of: the station it names, and the stations of the
     * members and of the guardians of the wards it names.
     *
     * @param audience who is meant
     * @return the station ids
     */
    public Set<Integer> findStationsReachedBy(StationAudience audience) {
        Set<Integer> stations = new HashSet<>(query("""
                SELECT DISTINCT sm.station_id
                FROM station_member sm
                WHERE sm.id = ANY(:member_ids::INT[])
                   OR sm.id IN (SELECT mm.manager_id FROM member_manager mm WHERE mm.managed_id = ANY(:ward_ids::INT[]));""")
                .single(call().bind("member_ids", List.copyOf(audience.memberIds()), PostgreSqlTypes.INTEGER)
                        .bind("ward_ids", List.copyOf(audience.wardIds()), PostgreSqlTypes.INTEGER))
                .map(row -> row.getInt("station_id"))
                .all());
        Integer whole = audience.wholeStationId();
        if (whole != null) stations.add(whole);
        Integer holders = audience.holdersStationId();
        if (holders != null) stations.add(holders);
        return stations;
    }

    private static Call hiding(Call call, HiddenNotifications hidden) {
        return call.bind("hidden_types", hidden.types().stream().map(Enum::name).toList(), PostgreSqlTypes.TEXT)
                .bind("hidden_routes", List.copyOf(hidden.mentionRoutes()), PostgreSqlTypes.TEXT);
    }

    /**
     * Snapshot of the latest notification state for a member.
     */
    public record Stamp(int maxId, Instant maxCreatedAt) {}

    /**
     * Which column names the reader of a feed, and their id in it.
     *
     * @param column the reader column, one of the two constants
     * @param id     the station member or cluster member
     */
    private record Feed(String column, int id) {
        private static final String STATION_COLUMN = "member_id";
        private static final String CLUSTER_COLUMN = "cluster_member_id";

        private static Feed of(Recipient recipient) {
            return switch (recipient) {
                case Recipient.OfStation station -> new Feed(STATION_COLUMN, station.memberId());
                case Recipient.OfCluster cluster -> new Feed(CLUSTER_COLUMN, cluster.clusterMemberId());
            };
        }
    }
}
