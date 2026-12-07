/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.repository;

import dev.chojo.ember.feature.generator.entity.LetterPage;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.owner.OwnerColumns;
import jakarta.inject.Singleton;

import java.util.Optional;

import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.owner.OwnerColumns.OWNED_BY;

/** The page a new letter template of a station or an association starts with, one per owner. */
@Singleton
public class LetterPageDefaultRepository {

    /**
     * @param owner the station or the association
     * @return the page its new templates start with, or empty where it keeps none
     */
    public Optional<LetterPage> find(Owner owner) {
        return query("SELECT page::text AS page FROM letter_page_default WHERE %s;", OWNED_BY)
                .single(OwnerColumns.bind(owner))
                .map(row -> LetterPage.parse(row.getString("page")))
                .first();
    }

    /**
     * Keeps the page an owner's new templates start with, in place of the one it kept before.
     *
     * @param owner the station or the association
     * @param page  the page
     */
    public void save(Owner owner, LetterPage page) {
        var row = OwnerColumns.bind(owner).bind("page", page.toJson());
        query("""
                        INSERT INTO letter_page_default(station_id, cluster_id, page)
                        VALUES (:station_id, :cluster_id, :page::jsonb)
                        ON CONFLICT ((coalesce(station_id, 0)), (coalesce(cluster_id, 0)))
                            DO UPDATE SET page = excluded.page, updated_at = now();""").single(row).insert();
    }
}
