/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.notifications.service;

import dev.chojo.ember.feature.notifications.entity.DigestGroup;

import java.util.Map;
import java.util.Optional;

/**
 * The one table of the pages a notification can open, for stations and associations alike.
 *
 * <p>A link names a page by the route name the app knows it by, which is also what the in-app list
 * navigates to; a mail or a feed needs the address behind that name, which is this table. Each name
 * is the {@code name} of a page file in the app, and a test holds the two to each other, so a name
 * the app does not know cannot reach a reader.
 *
 * <p>A recurring event has a date-aware route so the reader lands on the right occurrence, and a
 * board ticket is addressed by the board's short key and the ticket's number on it rather than by
 * primary keys, so the handlers pass {@code boardKey} and {@code ticketNumber}.
 */
final class NotificationPages {
    private static final String STATION_LANDING = "/org/dashboard/overview";
    private static final String CLUSTER_LANDING = "/cluster";
    private static final String STATION_PREFERENCES = "/org/profile/settings/notifications";
    private static final String CLUSTER_PREFERENCES = "/cluster/notifications";

    private static final Map<String, String> PATHS = Map.ofEntries(
            Map.entry("news-list", "/org/news"),
            Map.entry("news-detail", "/org/news/{id}"),
            Map.entry("kb-file", "/org/knowledge/file/{id}"),
            Map.entry("events-registrations", "/org/events/registrations"),
            Map.entry("events-upcoming", "/org/events/upcoming"),
            Map.entry("event-detail", "/org/events/{id}"),
            Map.entry("event-group", "/org/events/groups/{eventGroupId}"),
            Map.entry("event-detail-date", "/org/events/{id}/{date}"),
            Map.entry("federated-event-detail", "/org/federation/events/{stationUid}/{eventId}"),
            Map.entry("federated-event-group", "/org/federation/events/{stationUid}/groups/{eventGroupId}"),
            Map.entry("forms-list", "/org/forms"),
            Map.entry("forms-fill", "/org/forms/{id}/fill"),
            Map.entry("inventory-movements", "/org/inventory/movements"),
            Map.entry("inventory-movement-detail", "/org/inventory/movement/{id}"),
            Map.entry("inventory-procurement", "/org/inventory/procurement"),
            Map.entry("inventory-damaged", "/org/inventory/damaged"),
            Map.entry("inventory-lost", "/org/inventory/lost"),
            Map.entry("inventory-lending-request", "/org/inventory/lending/request/{id}"),
            Map.entry("inventory-self-check", "/org/inventory/self-check/{id}"),
            Map.entry("inventory-self-check-review", "/org/inventory/checks/self/{id}"),
            Map.entry("members-detail", "/org/members/detail/{id}"),
            Map.entry("members-changes", "/org/members/changes"),
            Map.entry("message-reports", "/org/messages/reports"),
            Map.entry("account-avatar", "/account/avatar"),
            Map.entry("members-list", "/org/members/list"),
            Map.entry("documents-store", "/org/documents/store"),
            Map.entry("documents-own", "/org/documents"),
            Map.entry("finance-reimbursements", "/org/finance/reimbursements"),
            Map.entry("finance-invoices", "/org/finance/invoices"),
            Map.entry("finance-invoice", "/org/finance/invoices/{id}"),
            Map.entry("finance-overview", "/org/finance"),
            Map.entry("station-signing", "/org/signing/{fieldId}"),
            Map.entry("waiting-lists", "/org/members/waiting-lists"),
            Map.entry("profile", "/org/profile"),
            Map.entry("profile-inventory", "/org/profile/inventory"),
            Map.entry("profile-managed", "/org/profile/managed"),
            Map.entry("dashboard-overview", STATION_LANDING),
            Map.entry("lost-and-found", "/org/lost-and-found"),
            Map.entry("procedure-list", "/org/procedures"),
            Map.entry("procedure-detail", "/org/procedures/{id}"),
            Map.entry("ticket-detail", "/org/boards/{boardKey}/tickets/{ticketNumber}"),
            Map.entry("station-manage-cluster", "/org/manage/cluster"),
            Map.entry("station-modules", "/org/manage/modules"),
            Map.entry("station-mail-import", "/org/manage/mail-import"),
            Map.entry("station-storage", "/org/monitoring/storage"),
            Map.entry("station-federation", "/org/federate"),
            Map.entry("station-federation-groups", "/org/federate/groups"),
            Map.entry("station-federation-group", "/org/federate/groups/{uid}"),
            Map.entry("cluster-overview", CLUSTER_LANDING),
            Map.entry("cluster-applications", "/cluster/applications"),
            Map.entry("cluster-members", "/cluster/members"),
            Map.entry("cluster-team", "/cluster/team"),
            Map.entry("cluster-inventory", "/cluster/inventory"),
            Map.entry("cluster-movements", "/cluster/inventory/movements"));

    private NotificationPages() {}

    /**
     * The address behind a route name, with its parameters still as {@code {name}} placeholders.
     *
     * @param route the route name a link carries
     * @return the address, or empty for a name the table does not know
     */
    static Optional<String> pathOf(String route) {
        return Optional.ofNullable(PATHS.get(route));
    }

    /**
     * Where a link the table does not know leads instead: the start page of the area it was read in.
     *
     * @param kind station or association
     * @return the address of that start page
     */
    static String landingOf(DigestGroup.Kind kind) {
        return switch (kind) {
            case STATION -> STATION_LANDING;
            case CLUSTER -> CLUSTER_LANDING;
        };
    }

    /**
     * Where a reader decides which notifications reach them by mail.
     *
     * @param kind station or association
     * @return the address of that preferences page
     */
    static String preferencesOf(DigestGroup.Kind kind) {
        return switch (kind) {
            case STATION -> STATION_PREFERENCES;
            case CLUSTER -> CLUSTER_PREFERENCES;
        };
    }

    /**
     * Every route name the table knows, with its address.
     *
     * @return the table
     */
    static Map<String, String> all() {
        return PATHS;
    }
}
