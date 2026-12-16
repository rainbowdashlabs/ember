/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.news.repository;

import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.share.ShareReachSql;
import dev.chojo.ember.feature.federation.share.ShareTargetKind;
import dev.chojo.ember.feature.news.entity.NewsFederationShare;
import dev.chojo.ember.feature.news.entity.NewsVisibilityRole;
import dev.chojo.ember.feature.restriction.RestrictionSql;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Repository for managing federated news sharing and comment author tracking.
 */
@Singleton
public class NewsFederationRepository {

    private static final String SHARE_COLUMNS = "id, news_id, scope, visibility_role";

    private static final String SHARED_NEWS = """
            SELECT %s
            FROM news_federation_share nfs
                JOIN news n ON n.id = nfs.news_id
            WHERE n.station_id = :station_id
              AND n.published_at IS NOT NULL
              AND %s;""";

    /**
     * Finds the federation share configuration for a news article.
     *
     * @param newsId the news article ID
     * @return the share, if configured
     */
    public Optional<NewsFederationShare> findShareByNews(int newsId) {
        return query("SELECT %s FROM news_federation_share WHERE news_id = :news_id;", SHARE_COLUMNS)
                .single(call().bind("news_id", newsId))
                .map(NewsFederationShare.map())
                .first();
    }

    /**
     * Creates or updates the federation share for a news article.
     *
     * @param newsId         the news article ID
     * @param scope          the sharing scope
     * @param visibilityRole the minimum visibility role on partner stations
     * @return the created or updated share
     */
    public NewsFederationShare setShare(int newsId, ShareScope scope, NewsVisibilityRole visibilityRole) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO news_federation_share(news_id, scope, visibility_role)
                VALUES (:news_id, :scope, :visibility_role)
                ON CONFLICT (news_id) DO UPDATE SET scope = :scope, visibility_role = :visibility_role
                RETURNING %s;""",
                call().bind("news_id", newsId).bind("scope", scope).bind("visibility_role", visibilityRole),
                NewsFederationShare.map(),
                SHARE_COLUMNS);
    }

    /**
     * Replaces all share targets for a given share by deleting existing ones and inserting the given partner IDs.
     *
     * @param shareId    the share ID
     * @param partnerIds the partner IDs to target
     */
    public void setShareTargets(int shareId, List<Integer> partnerIds) {
        query("DELETE FROM news_federation_share_target WHERE share_id = :share_id;")
                .single(call().bind("share_id", shareId))
                .delete();
        for (int partnerId : partnerIds) {
            query("INSERT INTO news_federation_share_target(share_id, partner_id) VALUES (:share_id, :partner_id);")
                    .single(call().bind("share_id", shareId).bind("partner_id", partnerId))
                    .insert();
        }
    }

    /**
     * Retrieves the partner IDs targeted by a share.
     *
     * @param shareId the share ID
     * @return the list of partner IDs
     */
    public List<Integer> findShareTargets(int shareId) {
        return query("SELECT partner_id FROM news_federation_share_target WHERE share_id = :share_id;")
                .single(call().bind("share_id", shareId))
                .map(row -> row.getInt("partner_id"))
                .all();
    }

    /**
     * Removes the federation share for a news article. Cascades to share targets.
     *
     * @param newsId the news article ID
     */
    public void removeShare(int newsId) {
        query("DELETE FROM news_federation_share WHERE news_id = :news_id;")
                .single(call().bind("news_id", newsId))
                .delete();
    }

    /**
     * Finds news IDs shared with a partner for a given station.
     * A news article is shared if it has scope='ALL_PARTNERS', or scope='SPECIFIC' and targets the partner or
     * a federation group that holds the pair. Only published news articles are returned.
     *
     * <p>An entry that not every member of the owning station may read is never among them, whatever
     * the share defines, the same way an event that not everybody may know about is never handed over.
     * Deciding it here rather than at each caller also settles the order the two settings were made
     * in: restricting an entry that was already shared withdraws it, and an entry that starts
     * restricted only reaches a partner once somebody deliberately lifts the restriction.
     *
     * @param partnerId the federation partner ID
     * @param stationId the station ID
     * @return the list of shared news IDs
     */
    public List<Integer> findSharedNewsIds(int partnerId, int stationId) {
        return query(SHARED_NEWS, "nfs.news_id", sharedNewsFilter())
                .single(call().bind("station_id", stationId).bind("partner_id", partnerId))
                .map(row -> row.getInt("news_id"))
                .all();
    }

    /**
     * The news shared with a partner, each with the federation groups its share is aimed at that hold the pair.
     *
     * @param partnerId the federation partner ID
     * @param stationId the station ID
     * @return the group uids per shared entry, in the order of {@link #findSharedNewsIds}
     */
    public Map<Integer, List<UUID>> findSharedNewsGroups(int partnerId, int stationId) {
        var reached = new LinkedHashMap<Integer, List<UUID>>();
        query(
                        SHARED_NEWS,
                        "nfs.news_id, "
                                + ShareReachSql.viaGroups(ShareTargetKind.NEWS, "nfs.scope", "nfs.id", ":partner_id"),
                        sharedNewsFilter())
                .single(call().bind("station_id", stationId).bind("partner_id", partnerId))
                .map(row -> Map.entry(row.getInt("news_id"), ShareReachSql.viaGroups(row)))
                .all()
                .forEach(entry -> reached.put(entry.getKey(), entry.getValue()));
        return reached;
    }

    private static String sharedNewsFilter() {
        return RestrictionSql.unrestricted(RestrictionType.NEWS, "n.id") + " AND "
                + ShareReachSql.reaches(ShareTargetKind.NEWS, "nfs.scope", "nfs.id", ":partner_id");
    }

    /**
     * Replaces the federation groups a news share is aimed at.
     *
     * @param shareId  the share ID
     * @param groupIds the local ids of the groups
     */
    public void setShareGroups(int shareId, List<Integer> groupIds) {
        ShareReachSql.replaceGroups(ShareTargetKind.NEWS, shareId, groupIds);
    }

    /**
     * The federation groups a news share is aimed at.
     *
     * @param shareId the share ID
     * @return the group uids
     */
    public List<UUID> findShareGroups(int shareId) {
        return ShareReachSql.findGroupUids(ShareTargetKind.NEWS, shareId);
    }

    /**
     * Finds the visibility role for a shared news article.
     *
     * @param newsId the news article ID
     * @return the visibility role, if the news is shared
     */
    public Optional<NewsVisibilityRole> findVisibilityRole(int newsId) {
        return query("SELECT visibility_role FROM news_federation_share WHERE news_id = :news_id;")
                .single(call().bind("news_id", newsId))
                .map(row -> row.getEnum("visibility_role", NewsVisibilityRole.class))
                .first();
    }
}
