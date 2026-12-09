/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.share;

/**
 * The target tables of one kind of share: the partners a share targets one by one, the federation groups it
 * targets, the column both use for the share, and the shares a station holds. Every name and query is a
 * compile-time constant fit to be spliced into SQL.
 */
public enum ShareTargetKind {
    /** An appointment shared on its own or as a part of an event group. */
    EVENT(
            "event_federation_share_target",
            "event_federation_share_target_group",
            "share_id",
            "SELECT s.id FROM event_federation_share s JOIN station_event o ON o.id = s.event_id"
                    + " WHERE o.station_id = :station_id"),
    /** A template, whose share the appointments made from it start with. */
    EVENT_TEMPLATE(
            "event_template_federation_share_target",
            "event_template_federation_share_target_group",
            "share_id",
            "SELECT s.id FROM event_template_federation_share s JOIN event_template o ON o.id = s.template_id"
                    + " WHERE o.station_id = :station_id"),
    /** An event group, whose share its parts carry. */
    EVENT_GROUP(
            "event_group_share_target",
            "event_group_share_target_group",
            "event_group_id",
            "SELECT id FROM event_group WHERE station_id = :station_id"),
    /** A news entry. */
    NEWS(
            "news_federation_share_target",
            "news_federation_share_target_group",
            "share_id",
            "SELECT s.id FROM news_federation_share s JOIN news o ON o.id = s.news_id WHERE o.station_id = :station_id"),
    /** A knowledge folder or article. */
    KNOWLEDGE(
            "federation_kb_share_target",
            "federation_kb_share_target_group",
            "share_id",
            "SELECT id FROM federation_kb_share WHERE station_id = :station_id"),
    /** A lending rule on an inventory, a kind or a piece. Its group targets carry a grant of their own. */
    INVENTORY(
            "federation_inventory_share_target",
            "federation_inventory_share_target_group",
            "share_id",
            "SELECT id FROM federation_inventory_share WHERE station_id = :station_id"),
    /** A quiz catalog. */
    QUIZ(
            "federation_quiz_share_target",
            "federation_quiz_share_target_group",
            "share_id",
            "SELECT id FROM federation_quiz_share WHERE station_id = :station_id"),
    /** A test protocol. */
    PROTOCOL(
            "federation_protocol_share_target",
            "federation_protocol_share_target_group",
            "share_id",
            "SELECT id FROM federation_protocol_share WHERE station_id = :station_id"),
    /**
     * A board. It has no scope: it reaches exactly its targets, and each target carries the access it gets, so
     * its targets are written by the board feature itself.
     */
    BOARD(
            "federation_board_share_target",
            "federation_board_share_target_group",
            "share_id",
            "SELECT s.id FROM federation_board_share s JOIN board o ON o.id = s.board_id WHERE o.station_id = :station_id");

    private final String partnerTable;
    private final String groupTable;
    private final String shareColumn;
    private final String sharesOfStation;

    ShareTargetKind(String partnerTable, String groupTable, String shareColumn, String sharesOfStation) {
        this.partnerTable = partnerTable;
        this.groupTable = groupTable;
        this.shareColumn = shareColumn;
        this.sharesOfStation = sharesOfStation;
    }

    /**
     * A query selecting the keys of every share of this kind one station holds, with the station bound as
     * {@code :station_id}.
     *
     * @return the query, without a trailing semicolon
     */
    public String sharesOfStation() {
        return sharesOfStation;
    }

    /**
     * The table of the partners a share targets, keyed by the share column and {@code partner_id}.
     *
     * @return the table name
     */
    public String partnerTable() {
        return partnerTable;
    }

    /**
     * The table of the federation groups a share targets, keyed by the share column and {@code group_id}.
     *
     * @return the table name
     */
    public String groupTable() {
        return groupTable;
    }

    /**
     * The column of both target tables that references the share.
     *
     * @return the column name
     */
    public String shareColumn() {
        return shareColumn;
    }
}
