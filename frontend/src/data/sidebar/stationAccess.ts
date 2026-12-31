/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {StationModule, StationPermission, type SidebarCounts} from '@/api/generated/schema'
import type {useSession} from '@/composables/useSession'
import {pageAccess} from '@/util/navTree'
import {STATION_NAV} from './stationNav'

type Session = ReturnType<typeof useSession>

/** Who opens a page: whoever holds any of these permissions, or whom the function lets in. */
type PageRule = readonly StationPermission[] | ((session: Session) => boolean)

const createsEvents: PageRule = session => session.canCreateEvents()

/**
 * Who opens a page, by route name, where the sidebar does not answer it: the pages without an entry, and the few
 * that open to more readers than their entry is listed for, since a notice or another page leads them there. The
 * permissions are those the server asks for to load the page, or to save it where the page is there to change
 * something.
 */
export const PAGE_RULES: Readonly<Record<string, PageRule>> = {
    'attendance-session': [StationPermission.ATTENDANCE_READ],
    'station-attendance-config-edit': [StationPermission.ATTENDANCE_CONFIGURE],
    'station-attendance-config-wizard': [StationPermission.ATTENDANCE_CONFIGURE],

    'board-archived': [StationPermission.BOARD_USE],
    'board-backlog': [StationPermission.BOARD_USE],
    'board-settings': [StationPermission.BOARD_EDIT],
    'board-view': [StationPermission.BOARD_USE],
    'ticket-create': [StationPermission.BOARD_USE],
    'ticket-detail': [StationPermission.BOARD_USE],

    'checklist-detail': [StationPermission.CHECKLIST_READ],

    'documents-template-edit': [StationPermission.DOCUMENT_TEMPLATE_EDIT],
    'documents-template-use': [StationPermission.DOCUMENT_TEMPLATE_EDIT],

    'event-batch': createsEvents,
    'event-edit': createsEvents,
    'event-group-edit': createsEvents,
    'event-group-new': createsEvents,
    'event-group-wizard': createsEvents,
    'event-new': createsEvents,
    'event-wizard': createsEvents,
    'event-template-edit': [StationPermission.EVENT_MANAGE_TEMPLATE],

    'federated-protocol': [StationPermission.PROTOCOL_MANAGER],
    'federated-quiz-catalog': [StationPermission.TEST_CATALOG_VIEW],
    'station-federation-group': [StationPermission.STATION_FEDERATION],
    'station-federation-partner': [StationPermission.STATION_FEDERATION],

    'forms-analytics': [StationPermission.POLL_VIEW_RESULTS],
    'forms-edit': [StationPermission.POLL_CREATE],
    'forms-wizard': [StationPermission.POLL_CREATE],

    'inventory-check-container-walk': [StationPermission.INVENTORY_CHECK],
    'inventory-check-member': [StationPermission.INVENTORY_CHECK],
    'inventory-check-result': [StationPermission.INVENTORY_CHECK],
    'inventory-checks': [StationPermission.INVENTORY_CHECK],
    'inventory-self-check-review': [StationPermission.INVENTORY_CHECK],
    'inventory-container-detail': [StationPermission.INVENTORY_READ],
    'inventory-create-wizard': [StationPermission.INVENTORY_CREATE],
    'inventory-detail': [StationPermission.INVENTORY_READ],
    'inventory-edit': [StationPermission.INVENTORY_EDIT],
    'inventory-intake': [StationPermission.INVENTORY_CREATE_EXTERNAL, StationPermission.INVENTORY_CREATE_INTERNAL],
    'inventory-item-detail': [StationPermission.INVENTORY_READ],
    'inventory-move': [StationPermission.INVENTORY_EDIT],
    'inventory-procurement': session => session.isModuleEnabled(StationModule.INVENTORY_PROCUREMENT)
        && (session.hasPermission(StationPermission.INVENTORY_PROCUREMENT) || session.hasPermission(StationPermission.INVENTORY_READ)),
    'inventory-tidy': [StationPermission.INVENTORY_EDIT],
    'inventory-lending-blocks-create': [StationPermission.INVENTORY_LENDING_MANAGER],
    'inventory-lending-collect': [StationPermission.INVENTORY_LENDING_REQUEST],
    'inventory-lending-product': [StationPermission.INVENTORY_LENDING_REQUEST],
    'inventory-lending-request': [StationPermission.INVENTORY_LENDING_REQUEST, StationPermission.INVENTORY_LENDING_MANAGER],

    'members-changes': [StationPermission.MEMBER_LIST, StationPermission.MEMBER_CHANGES],
    'members-detail': [StationPermission.MEMBER_LIST, StationPermission.TEST_RESULT_READ],
    'members-edit': session => session.hasPermission(StationPermission.MEMBER_LIST) || session.canEditMemberAccounts(),
    'members-import': [StationPermission.MEMBER_EDIT],
    'members-import-team': [StationPermission.MEMBER_EDIT],
    'members-import-update': [StationPermission.MEMBER_LIST],
    'waiting-list-create-entry': [StationPermission.WAITLIST_ADD],
    'waiting-list-detail': [StationPermission.WAITLIST_READ],
    'waiting-list-entry': [StationPermission.WAITLIST_READ],
    'waiting-list-fields': [StationPermission.WAITLIST_EDIT],

    'news-create': [StationPermission.NEWS_EDIT],
    'news-edit': [StationPermission.NEWS_EDIT],

    'page-editor': [StationPermission.PAGE_EDIT],
    'pages-forms-create': [StationPermission.PAGE_EDIT],
    'pages-forms-edit': [StationPermission.PAGE_EDIT],
    'pages-forms-submissions': [StationPermission.PAGE_FORMS_VIEW],
    'pages-polls-analytics': [StationPermission.PAGE_POLLS_VIEW],
    'pages-polls-create': [StationPermission.PAGE_EDIT],
    'pages-polls-edit': [StationPermission.PAGE_EDIT],

    'procedure-create': [StationPermission.PROCEDURE_EDIT],
    'procedure-edit': [StationPermission.PROCEDURE_EDIT],
    'procedure-template-edit': [StationPermission.PROCEDURE_MANAGER],

    'protocol-detail': [StationPermission.PROTOCOL_TESTER],
    'protocol-evaluation': [StationPermission.PROTOCOL_TESTER],
    'protocol-grade': [StationPermission.PROTOCOL_TESTER],
    'protocol-run-detail': [StationPermission.PROTOCOL_TESTER],
    'protocol-run-plan': [StationPermission.PROTOCOL_CREATE],

    'quiz-catalog-create-import': [StationPermission.TEST_CATALOG_EDIT],
    'quiz-catalog-detail': [StationPermission.TEST_CATALOG_VIEW, StationPermission.TEST_RESULT_READ],
    'quiz-catalog-generate': [StationPermission.TEST_CATALOG_EDIT],
    'quiz-catalog-import': [StationPermission.TEST_CATALOG_EDIT],
    'quiz-catalog-mc-fill': [StationPermission.TEST_CATALOG_EDIT],
    'quiz-live': [StationPermission.QUIZ_LIVE_HOST],
    'quiz-paper-entry': [StationPermission.TEST_REVIEW],
    'quiz-test-create': [StationPermission.TEST_CONFIGURE],
    'quiz-test-edit': [StationPermission.TEST_CONFIGURE],
    'quiz-test-evaluate': [StationPermission.TEST_RESULT_READ],
    'quiz-test-link': [StationPermission.TEST_CONFIGURE],

    'station-moved-delete': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup-address': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup-branding': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup-federation': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup-finish': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup-first-event': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup-groups': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup-invites': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup-kb-seed': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup-mail': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup-member-types': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup-modules': [StationPermission.STATION_ADMINISTRATOR],
    'station-setup-welcome': [StationPermission.STATION_ADMINISTRATOR],
    'station-storage': [StationPermission.STATION_MANAGER, StationPermission.STATION_ADMINISTRATOR],
}

/** Counts that hold something of everything: how much waits for a reader never closes a page. */
const EVERY_COUNT = new Proxy({}, {get: () => 1}) as SidebarCounts

/**
 * Whether the reader may open a page of the organisation area. A page in {@link PAGE_RULES} follows its rule and
 * any other its sidebar entry, so whoever sees an entry opens its page. One named in neither is open to every
 * member, its content being the server's to hand out.
 *
 * @param page    the route name and the path of the page
 * @param session the loaded session of the reader at the tab's station
 * @returns whether the page opens
 */
export function mayOpenStationPage(page: {name?: unknown, path: string}, session: Session): boolean {
    const rule = PAGE_RULES[String(page.name)]
    if (rule) return typeof rule === 'function' ? rule(session) : rule.some(permission => session.hasPermission(permission))
    const listed = pageAccess(STATION_NAV, {session, counts: EVERY_COUNT, boards: [], boardBookmarks: [], setupSteps: []})
    return listed.get(page.path.replace(/\/+$/, '')) ?? true
}
