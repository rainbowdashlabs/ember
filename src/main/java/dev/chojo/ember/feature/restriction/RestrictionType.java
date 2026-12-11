/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.restriction;

import dev.chojo.ember.api.auth.StationPermission;

/**
 * Defines the restriction table, foreign key column, entity table, entity ID column,
 * combination mode column and management permission for each entity type that supports
 * restrictions.
 * <p>
 * The management permission is checked in Java (not SQL) -
 * a member with this permission bypasses restrictions entirely.
 * <p>
 * An entity may carry more than one list, which is why the mode column is named here rather than
 * assumed: an event defines separately who may see it and who may register for it, and each answer
 * combines its parts on its own terms.
 */
public enum RestrictionType {
    EVENT("event_restriction", "event_id", "station_event", "id", "restriction_mode", StationPermission.EVENT_MANAGER),
    EVENT_VIEW(
            "event_view_restriction",
            "event_id",
            "station_event",
            "id",
            "view_restriction_mode",
            StationPermission.EVENT_MANAGER),
    EVENT_TEMPLATE(
            "event_template_restriction",
            "template_id",
            "event_template",
            "id",
            "restriction_mode",
            StationPermission.EVENT_MANAGER),
    EVENT_TEMPLATE_VIEW(
            "event_template_view_restriction",
            "template_id",
            "event_template",
            "id",
            "view_restriction_mode",
            StationPermission.EVENT_MANAGER),
    EVENT_GROUP(
            "event_group_restriction",
            "event_group_id",
            "event_group",
            "id",
            "restriction_mode",
            StationPermission.EVENT_MANAGER),
    EVENT_GROUP_VIEW(
            "event_group_view_restriction",
            "event_group_id",
            "event_group",
            "id",
            "view_restriction_mode",
            StationPermission.EVENT_MANAGER),
    QUIZ_TEST(
            "quiz_test_restriction", "test_id", "quiz_test", "id", "restriction_mode", StationPermission.TEST_MANAGER),
    FORM("form_restriction", "form_id", "form", "id", "restriction_mode", StationPermission.POLL_MANAGER),
    NEWS("news_restriction", "news_id", "news", "id", "restriction_mode", StationPermission.NEWS_MANAGER),
    KB_FOLDER(
            "kb_access_grant", "folder_id", "kb_folder", "id", "restriction_mode", StationPermission.KNOWLEDGE_MANAGER),
    KB_FILE("kb_access_grant", "file_id", "kb_file", "id", "restriction_mode", StationPermission.KNOWLEDGE_MANAGER),
    DOCUMENT_TEMPLATE(
            "document_template_restriction",
            "template_id",
            "document_template",
            "id",
            "restriction_mode",
            StationPermission.DOCUMENT_TEMPLATE_EDIT),
    DOCUMENT_TEMPLATE_STATION_USE(
            "document_template_station_use_restriction",
            "use_id",
            "document_template_station_use",
            "id",
            "restriction_mode",
            StationPermission.DOCUMENT_TEMPLATE_EDIT),
    /**
     * Whom the witnesses of a station reach, one audience per station. Its manager permission is the one
     * that sets it; it never lets a person through, since the audience is about whom a witness picks.
     */
    WITNESS_REACH(
            "witness_reach_restriction",
            "station_id",
            "station",
            "id",
            "witness_reach_mode",
            StationPermission.MEMBER_MANAGER),
    ATTENDANCE_TEMPLATE_TIME_RULE(
            "attendance_template_time_rule_restriction",
            "rule_id",
            "attendance_template_time_rule",
            "id",
            "restriction_mode",
            StationPermission.ATTENDANCE_CONFIGURE,
            false),
    ATTENDANCE_SESSION_TIME_RULE(
            "attendance_session_time_rule_restriction",
            "rule_id",
            "attendance_session_time_rule",
            "id",
            "restriction_mode",
            StationPermission.ATTENDANCE_EDIT,
            false),
    /**
     * The managing party of a procedure: who sees its public steps, ticks the steps marked for them and is
     * notified.
     */
    PROCEDURE(
            "procedure_restriction",
            "procedure_id",
            "procedure",
            "id",
            "restriction_mode",
            StationPermission.PROCEDURE_EDIT,
            true,
            true),
    /**
     * The managing party a procedure template hands to every procedure started from it. It guards
     * nothing itself: the procedure gets a copy, which is what decides.
     */
    PROCEDURE_TEMPLATE(
            "procedure_template_restriction",
            "template_id",
            "procedure_template",
            "id",
            "restriction_mode",
            StationPermission.PROCEDURE_MANAGER,
            false,
            true),
    /**
     * Whom a station chat is for. It guards nothing itself: the chat's members follow it, and the
     * members' rows are what lets somebody read the chat. Its audience is kept to those who handle
     * the station's chats, since it shows who talks with whom.
     */
    STATION_CHAT(
            "conversation_restriction",
            "conversation_id",
            "conversation",
            "id",
            "restriction_mode",
            StationPermission.MESSAGE_CHAT_EDIT,
            false,
            true),
    /**
     * Who manages an event category: they run its events and their sign-ups without the station-wide right
     * to edit events. Read without a bypass through {@code RestrictionService.restrictedTo}, so a category
     * without managers is left to the holders of that right alone. It grants management and hides nothing.
     */
    EVENT_CATEGORY(
            "event_category_restriction",
            "category_id",
            "event_category",
            "id",
            "restriction_mode",
            StationPermission.EVENT_EDIT,
            false,
            true),
    /**
     * Who keeps the books of a finance account. Nobody passes it for holding the finance permission: an
     * account naming nobody is kept by nobody, which is why it is only read through
     * {@code RestrictionService.restrictedTo}.
     */
    FINANCE_ACCOUNT_BOOKKEEPERS(
            "finance_account_bookkeeper_restriction",
            "account_id",
            "finance_account",
            "id",
            "bookkeeper_restriction_mode",
            StationPermission.FINANCE_MANAGER,
            true,
            true),
    /**
     * Who reads a finance account without booking on it. Read like the bookkeepers, so an account naming
     * no viewer is read by its bookkeepers only.
     */
    FINANCE_ACCOUNT_VIEWERS(
            "finance_account_viewer_restriction",
            "account_id",
            "finance_account",
            "id",
            "viewer_restriction_mode",
            StationPermission.FINANCE_MANAGER,
            true,
            true),
    /**
     * Who keeps the books of one fund of an account without keeping the books of the whole account. Read like
     * the account audiences, without a bypass, so a fund naming nobody is kept only by the account's bookkeepers.
     */
    FINANCE_FUND_BOOKKEEPERS(
            "finance_fund_bookkeeper_restriction",
            "fund_id",
            "finance_fund",
            "id",
            "bookkeeper_restriction_mode",
            StationPermission.FINANCE_MANAGER,
            true,
            true),
    /** Who reads one fund of an account without reading the whole account. Read like the fund bookkeepers. */
    FINANCE_FUND_VIEWERS(
            "finance_fund_viewer_restriction",
            "fund_id",
            "finance_fund",
            "id",
            "viewer_restriction_mode",
            StationPermission.FINANCE_MANAGER,
            true,
            true),
    /**
     * Who owns a budget and looks after everything below it. Read like the account audiences, without a
     * bypass, so a budget naming nobody is owned by nobody.
     */
    FINANCE_BUDGET_OWNERS(
            "finance_budget_owner_restriction",
            "budget_id",
            "finance_budget",
            "id",
            "owner_restriction_mode",
            StationPermission.FINANCE_MANAGER,
            true,
            true),
    /**
     * Who of this station keeps the books of an account a partner station shares as manager. Read without a
     * bypass, so a shared account naming nobody gives nobody access.
     */
    FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS(
            "finance_partner_account_bookkeeper_restriction",
            "account_id",
            "finance_partner_account",
            "id",
            "bookkeeper_restriction_mode",
            StationPermission.FINANCE_MANAGER,
            true,
            true),
    /** Who of this station reads an account a partner station shares, read like its bookkeepers. */
    FINANCE_PARTNER_ACCOUNT_VIEWERS(
            "finance_partner_account_viewer_restriction",
            "account_id",
            "finance_partner_account",
            "id",
            "viewer_restriction_mode",
            StationPermission.FINANCE_MANAGER,
            true,
            true),
    /** Who of this station owns a budget a partner station gives to it, read like the account audiences. */
    FINANCE_PARTNER_BUDGET_OWNERS(
            "finance_partner_budget_owner_restriction",
            "budget_id",
            "finance_partner_budget",
            "id",
            "owner_restriction_mode",
            StationPermission.FINANCE_MANAGER,
            true,
            true),
    /**
     * Who pays a standing fee. It guards nothing: it is only read for the members each period takes in, and an
     * audience naming nobody takes in every member.
     */
    FINANCE_DUES_FEE_PAYERS(
            "finance_dues_fee_payer_restriction",
            "fee_id",
            "finance_dues_fee",
            "id",
            "payer_restriction_mode",
            StationPermission.FINANCE_MANAGER,
            false,
            true);

    private final String table;
    private final String fkColumn;
    private final String entityTable;
    private final String entityIdColumn;
    private final String modeColumn;
    private final StationPermission managerPermission;
    private final boolean guardsVisibility;
    private final boolean privateAudience;

    RestrictionType(
            String table,
            String fkColumn,
            String entityTable,
            String entityIdColumn,
            String modeColumn,
            StationPermission managerPermission) {
        this(table, fkColumn, entityTable, entityIdColumn, modeColumn, managerPermission, true);
    }

    RestrictionType(
            String table,
            String fkColumn,
            String entityTable,
            String entityIdColumn,
            String modeColumn,
            StationPermission managerPermission,
            boolean guardsVisibility) {
        this(table, fkColumn, entityTable, entityIdColumn, modeColumn, managerPermission, guardsVisibility, false);
    }

    RestrictionType(
            String table,
            String fkColumn,
            String entityTable,
            String entityIdColumn,
            String modeColumn,
            StationPermission managerPermission,
            boolean guardsVisibility,
            boolean privateAudience) {
        this.guardsVisibility = guardsVisibility;
        this.privateAudience = privateAudience;
        this.table = table;
        this.fkColumn = fkColumn;
        this.entityTable = entityTable;
        this.entityIdColumn = entityIdColumn;
        this.modeColumn = modeColumn;
        this.managerPermission = managerPermission;
    }

    public String table() {
        return table;
    }

    public String fkColumn() {
        return fkColumn;
    }

    public String entityTable() {
        return entityTable;
    }

    public String entityIdColumn() {
        return entityIdColumn;
    }

    public String modeColumn() {
        return modeColumn;
    }

    public StationPermission managerPermission() {
        return managerPermission;
    }

    /**
     * Whether the restriction decides who may see or use something.
     *
     * <p>The attendance time rules do not: they name who is credited with preparation and follow-up
     * time, and are only ever read and written through this registry. They never go through a
     * visibility check, whose manager bypass would credit every attendance editor, and they do not
     * keep a group from being deleted: a rule that loses a group it named stops crediting anybody.
     *
     * @return true for every restriction guarding visibility or use
     */
    public boolean guardsVisibility() {
        return guardsVisibility;
    }

    /**
     * Whether who the restriction takes in is itself kept from those who do not manage it. A procedure's
     * managing party is: a member picker narrowed to it would show a member who runs nothing who does.
     *
     * @return true where only those holding the manager permission may see who passes
     */
    public boolean privateAudience() {
        return privateAudience;
    }
}
