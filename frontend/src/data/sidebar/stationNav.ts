/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {type Board, type EnrichedBookmark, type FinanceRoles, type SidebarCounts, StationModule, StationPermission} from '@/api/generated/schema'
import type {useSession} from '@/composables/useSession'
import type {NavEntryDef, NavPageDef} from '@/data/sidebar/navTypes'

/** One step of the station's first setup, as its sidebar entry shows it. */
export interface SetupNavStep {
    key: string
    to: string
    label: string
    complete: boolean
    applicable: boolean
}

/** What the station sidebar's conditions read: the reader's session, the counts and the runtime lists. */
export interface StationNavContext {
    session: ReturnType<typeof useSession>
    counts: SidebarCounts
    boards: readonly Pick<Board, 'id' | 'name' | 'shortKey'>[]
    boardBookmarks: readonly Pick<EnrichedBookmark, 'id' | 'partnerStationUid' | 'remoteBoardShortKey' | 'remoteBoardName'>[]
    setupSteps: readonly SetupNavStep[]
}

type Entry = NavEntryDef<StationNavContext>
type Page = NavPageDef<StationNavContext>
type Condition = (context: StationNavContext) => boolean

function can(permission: StationPermission): Condition {
    return ({session}) => session.hasPermission(permission)
}

function canAny(...permissions: StationPermission[]): Condition {
    return ({session}) => permissions.some(permission => session.hasPermission(permission))
}

function runs(module: StationModule): Condition {
    return ({session}) => session.isModuleEnabled(module)
}

/** Whether messages are on for the instance; an administrator can turn them off for everybody. */
const messagesOn: Condition = ({session}) => session.sessionInfo.value?.messagesEnabled !== false

function either(first: Condition, second: Condition): Condition {
    return context => first(context) || second(context)
}

/** Absences are read by appointments and by attendance; with both switched off nothing reads them. */
const readsAbsences: Condition = either(runs(StationModule.EVENTS), runs(StationModule.ATTENDANCE))

/** Mail rules file into the documents or into the finance inbox; with both switched off nothing takes mail in. */
const filesMail: Condition = either(runs(StationModule.DOCUMENTS), runs(StationModule.FINANCE))

/**
 * Whether the reader holds a role in the station's finances, as the session carries it. A finance page is listed
 * only where its reader has something there, so nobody opens a page that is empty or refuses them.
 */
function holdsFinance(role: keyof FinanceRoles): Condition {
    return ({session}) => session.sessionInfo.value?.finance?.[role] === true
}

function both(first: Condition, second: Condition): Condition {
    return context => first(context) && second(context)
}

/**
 * Whoever opens the station chats: they sit in the station's management, so this also opens that
 * section for somebody who holds no other right in it.
 */
const managesChats = both(messagesOn, can(StationPermission.MESSAGE_CHAT_EDIT))

/**
 * The media library is shared by everything that authors content, so any one of the three content
 * permissions opens it. Members without one still reach it through an editor, where they see what
 * they uploaded themselves.
 */
const canBrowseMedia = canAny(StationPermission.PAGE_EDIT, StationPermission.NEWS_EDIT, StationPermission.KNOWLEDGE_EDIT)

/**
 * Whether tests belong in the quiz section for this reader: the station runs them, and the reader
 * may write a test sheet or sit one. Somebody who may do neither sees the section as a station that
 * runs no tests shows it.
 */
const takesProtocols: Condition = context => runs(StationModule.TEST_PROTOCOL)(context)
    && (can(StationPermission.PROTOCOL_CREATE)(context) || context.session.canTestProtocol())

const runsQuiz = runs(StationModule.QUIZ)
/** The station's own figures: traffic, insights, feeds and storage. */
const stationAdmin = can(StationPermission.STATION_ADMINISTRATOR)
/** Reported chat messages, for whoever looks after the station's chats while messaging is on. */
const managesChatReports = both(messagesOn, can(StationPermission.MESSAGE_CHAT_MODERATE))
const readsStatistics = can(StationPermission.STATION_STATISTICS)

/**
 * Named after the halves it still carries: a station that runs its tests but no quiz should not read
 * "Quiz" in the sidebar.
 */
function quizLabel(context: StationNavContext): string {
    if (runsQuiz(context) && takesProtocols(context)) return 'sidebar.quizAndProtocols'
    if (takesProtocols(context)) return 'sidebar.protocolsGroup'
    return 'sidebar.quiz'
}

/** With only one of quiz and tests there is nothing to separate, and a subgroup would be a level for its own sake. */
const quizFlat: Condition = context => !(runsQuiz(context) && takesProtocols(context))

function boardPages({boards, boardBookmarks}: StationNavContext): Page[] {
    const own = boards.map((board): Page => ({
        kind: 'page',
        key: `board-${board.id}`,
        label: 'sidebar.boards',
        text: board.name,
        icon: 'table-columns',
        to: `/org/boards/${board.shortKey}`,
    }))
    const bookmarked = boardBookmarks.map((bookmark): Page => ({
        kind: 'page',
        key: `fed-board-${bookmark.id}`,
        label: 'sidebar.boards',
        text: bookmark.remoteBoardName,
        icon: 'table-columns',
        trailingIcon: 'arrow-right-arrow-left',
        to: `/org/federation/boards/${bookmark.partnerStationUid}/${bookmark.remoteBoardShortKey}`,
    }))
    return [...own, ...bookmarked]
}

function setupPages({setupSteps}: StationNavContext): Page[] {
    return setupSteps.map((step): Page => ({
        kind: 'page',
        key: step.key,
        label: step.label,
        icon: step.complete ? 'circle-check' : 'circle',
        to: step.to,
        dimmed: () => !step.applicable,
    }))
}

const QUIZ_PAGES: Page[] = [
    {kind: 'page', key: 'quiz-catalogs', label: 'sidebar.quizCatalogs', icon: 'book', to: '/org/quiz/catalogs', visible: can(StationPermission.TEST_CATALOG_VIEW)},
    {kind: 'page', key: 'quiz-tests', label: 'sidebar.quizTests', icon: 'file-lines', to: '/org/quiz/tests'},
    {kind: 'page', key: 'quiz-training', label: 'sidebar.quizTraining', icon: 'brain', to: '/org/quiz/training', onboarding: 'nav.quiz.training'},
]

const PROTOCOL_PAGES: Page[] = [
    {kind: 'page', key: 'protocol-list', label: 'sidebar.protocols', icon: 'clipboard-list', to: '/org/protocols', visible: can(StationPermission.PROTOCOL_CREATE)},
    {kind: 'page', key: 'protocol-run-list', label: 'sidebar.protocolRuns', icon: 'clipboard-check', to: '/org/protocols/runs', visible: ({session}) => session.canTestProtocol()},
]

/** The sidebar of a station that has moved to another installation: only what is left to do here. */
export const MOVED_STATION_NAV: Entry[] = [
    {kind: 'page', key: 'station-moved', label: 'sidebar.stationMoved', icon: 'map-location-dot', to: '/org/moved'},
    {kind: 'page', key: 'station-moved-delete', label: 'pages.station-moved.tabDelete', icon: 'trash', to: '/org/moved/delete', visible: can(StationPermission.STATION_ADMINISTRATOR)},
]

/** The station sidebar, in order. */
export const STATION_NAV: Entry[] = [
    {
        kind: 'group', key: 'setup', label: 'setup.headerTitle', icon: 'rocket', prefix: ['/org/setup'],
        visible: context => can(StationPermission.STATION_ADMINISTRATOR)(context) && context.session.sessionInfo.value?.setupCompletedAt == null,
        children: [
            {kind: 'page', key: 'station-setup', label: 'sidebar.overview', icon: 'list-check', to: '/org/setup'},
            setupPages,
        ],
    },
    {
        kind: 'page', key: 'dashboard-overview', label: 'sidebar.dashboard', icon: 'gauge', to: '/org/dashboard/overview',
        onboarding: 'nav.dashboard', badge: ({counts}) => counts.notifications,
    },
    {kind: 'page', key: 'station-requirements', label: 'sidebar.requirements', icon: 'clipboard-check', to: '/org/requirements', badge: ({counts}) => counts.requirements, visible: ({counts}) => counts.requirements > 0},
    {kind: 'page', key: 'news-list', label: 'sidebar.news', icon: 'newspaper', to: '/org/news', onboarding: 'nav.news', visible: runs(StationModule.NEWS)},
    {
        kind: 'group', key: 'profile-section', label: 'sidebar.profile', icon: 'user', onboarding: 'nav.profile',
        children: [
            {kind: 'page', key: 'profile', label: 'sidebar.myProfile', icon: 'user', to: '/org/profile', onboarding: 'nav.profile'},
            {kind: 'page', key: 'profile-absences', label: 'sidebar.absences', icon: 'calendar-days', to: '/org/profile/absences', onboarding: 'nav.profile.absences', visible: readsAbsences},
            {kind: 'page', key: 'profile-managed', label: 'sidebar.managedProfiles', icon: 'users', to: '/org/profile/managed', onboarding: 'nav.profile.managed', visible: ({session}) => session.isGuardian()},
            {kind: 'page', key: 'profile-notifications', label: 'sidebar.notifications', icon: 'bell', to: '/org/profile/settings/notifications', onboarding: 'nav.profile.notifications'},
        ],
    },
    {
        kind: 'group', key: 'members', label: 'sidebar.members', icon: 'users', prefix: ['/org/members'], onboarding: 'nav.members',
        visible: ({session}) => session.hasAnyMemberPermission() || session.hasAnyWaitlistPermission(),
        badge: ({counts}) => counts.pendingChanges + counts.waitingListEntries,
        children: [
            {kind: 'page', key: 'members-list', label: 'sidebar.memberList', icon: 'users', to: '/org/members/list', visible: can(StationPermission.MEMBER_LIST)},
            {kind: 'page', key: 'members-create', label: 'sidebar.create', icon: 'user-plus', to: '/org/members/create', onboarding: 'nav.members.create', visible: can(StationPermission.MEMBER_EDIT)},
            {kind: 'page', key: 'members-groups', label: 'sidebar.groups', icon: 'layer-group', to: '/org/members/groups', onboarding: 'nav.members.groups', visible: can(StationPermission.MEMBER_MANAGE_GROUP)},
            {kind: 'page', key: 'members-tags', label: 'sidebar.tags', icon: 'hashtag', to: '/org/members/tags', visible: can(StationPermission.MEMBER_MANAGE_TAGS)},
            {kind: 'page', key: 'members-changes', label: 'sidebar.changes', icon: 'bell', to: '/org/members/changes', badge: ({counts}) => counts.pendingChanges, visible: can(StationPermission.MEMBER_CHANGES)},
            {kind: 'page', key: 'members-former', label: 'sidebar.formerMembers', icon: 'user-slash', to: '/org/members/former', visible: can(StationPermission.MEMBER_EDIT)},
            {
                kind: 'page', key: 'waiting-lists', label: 'sidebar.waitingLists', icon: 'clipboard-list', to: '/org/members/waiting-lists',
                badge: ({counts}) => counts.waitingListEntries,
                visible: context => runs(StationModule.WAITING_LIST)(context) && context.session.hasAnyWaitlistPermission(),
            },
            {
                kind: 'group', key: 'members-settings', label: 'sidebar.settings', icon: 'gears',
                children: [
                    {kind: 'page', key: 'members-type-permissions', label: 'sidebar.typePermissions', icon: 'shield', to: '/org/members/type-permissions', onboarding: 'nav.members.type-permissions', visible: ({session}) => session.canManageMembers()},
                    {kind: 'page', key: 'station-members-config', label: 'sidebar.membersConfig', icon: 'users-gear', to: '/org/members/config', visible: can(StationPermission.MEMBER_FIELDS)},
                ],
            },
        ],
    },
    {
        kind: 'group', key: 'documents', label: 'sidebar.documents', icon: 'file', visible: runs(StationModule.DOCUMENTS),
        children: [
            {kind: 'page', key: 'documents-own', label: 'sidebar.ownDocuments', icon: 'file', to: '/org/documents'},
            {kind: 'page', key: 'documents-self-service', label: 'sidebar.documentSelfService', icon: 'file-circle-plus', to: '/org/documents/self-service', visible: ({counts}) => counts.selfServiceDocuments > 0},
            {kind: 'page', key: 'documents-witness-signing', label: 'sidebar.witnessSigning', icon: 'signature', to: '/org/signing/witness', visible: can(StationPermission.DOCUMENT_SIGN_OTHERS)},
            {
                kind: 'group', key: 'documents-archive', label: 'sidebar.documentArchive', icon: 'box-archive',
                children: [
                    {kind: 'page', key: 'documents-store', label: 'sidebar.documentStore', icon: 'box-archive', to: '/org/documents/store', visible: canAny(StationPermission.DOCUMENT_READ, StationPermission.DOCUMENT_READ_MEMBER)},
                    {kind: 'page', key: 'documents-generated', label: 'sidebar.generatedDocuments', icon: 'clock-rotate-left', to: '/org/documents/generated', visible: can(StationPermission.DOCUMENT_READ_MEMBER)},
                ],
            },
            {
                kind: 'group', key: 'documents-design', label: 'sidebar.documentDesign', icon: 'file-signature', visible: can(StationPermission.DOCUMENT_TEMPLATE_EDIT),
                children: [
                    {kind: 'page', key: 'documents-templates', label: 'sidebar.documentTemplates', icon: 'file-signature', to: '/org/documents/templates'},
                    {kind: 'page', key: 'documents-letter-edges', label: 'sidebar.letterEdges', icon: 'heading', to: '/org/documents/letterheads'},
                    {kind: 'page', key: 'documents-fonts', label: 'sidebar.documentFonts', icon: 'font', to: '/org/documents/fonts'},
                    {kind: 'page', key: 'documents-page-defaults', label: 'sidebar.pageDefaults', icon: 'sliders', to: '/org/documents/page-defaults'},
                ],
            },
        ],
    },
    {
        kind: 'group', key: 'finance', label: 'sidebar.finance', icon: 'coins', prefix: ['/org/finance'], visible: runs(StationModule.FINANCE),
        badge: ({counts}) => counts.financeOwn + counts.financeInvoices + counts.financeReimbursements,
        children: [
            {kind: 'page', key: 'finance-overview', label: 'sidebar.financeOverview', icon: 'wallet', to: '/org/finance', badge: ({counts}) => counts.financeOwn},
            {kind: 'page', key: 'finance-budgets', label: 'sidebar.financeBudgets', icon: 'piggy-bank', to: '/org/finance/budgets', visible: holdsFinance('readsBudgetPlan')},
            {kind: 'page', key: 'finance-accounts', label: 'sidebar.financeAccounts', icon: 'building-columns', to: '/org/finance/accounts', visible: either(holdsFinance('readsAccount'), can(StationPermission.FINANCE_MANAGER))},
            {
                kind: 'group', key: 'finance-bookkeeping', label: 'sidebar.financeBookkeeping', icon: 'book',
                badge: ({counts}) => counts.financeInvoices + counts.financeReimbursements,
                children: [
                    {kind: 'page', key: 'finance-invoices', label: 'sidebar.financeInvoices', icon: 'file-invoice-dollar', to: '/org/finance/invoices', badge: ({counts}) => counts.financeInvoices, visible: either(holdsFinance('sortsInbox'), holdsFinance('keepsFundBooks'))},
                    {kind: 'page', key: 'finance-reimbursements', label: 'sidebar.financeReimbursements', icon: 'hand-holding-dollar', to: '/org/finance/reimbursements', badge: ({counts}) => counts.financeReimbursements, visible: holdsFinance('worksReimbursements')},
                    {kind: 'page', key: 'finance-dues', label: 'sidebar.financeDues', icon: 'money-check', to: '/org/finance/dues', visible: holdsFinance('readsStationAccount')},
                ],
            },
            {
                kind: 'group', key: 'finance-filing', label: 'sidebar.financeFiling', icon: 'folder-open',
                children: [
                    {kind: 'page', key: 'finance-documents', label: 'sidebar.financeDocuments', icon: 'receipt', to: '/org/finance/documents', visible: holdsFinance('keepsBooks')},
                    {kind: 'page', key: 'finance-address-book', label: 'sidebar.financeAddressBook', icon: 'address-book', to: '/org/finance/address-book', visible: holdsFinance('keepsBooks')},
                ],
            },
            {kind: 'page', key: 'finance-setup', label: 'sidebar.financeSetup', icon: 'sliders', to: '/org/finance/setup', visible: can(StationPermission.FINANCE_MANAGER)},
        ],
    },
    {
        kind: 'group', key: 'inventory', label: 'sidebar.inventory', icon: 'boxes-stacked', prefix: ['/org/inventory'], onboarding: 'nav.inventory',
        visible: runs(StationModule.INVENTORY),
        badge: ({counts, session}) =>
            (session.isModuleEnabled(StationModule.INVENTORY_MOVEMENTS) ? counts.openMovements : 0)
            + (session.isModuleEnabled(StationModule.INVENTORY_LENDING) ? counts.lendingRequests : 0),
        children: [
            {kind: 'page', key: 'inventory-overview', label: 'sidebar.inventoryOverview', icon: 'boxes-stacked', to: '/org/inventory', visible: can(StationPermission.INVENTORY_READ)},
            {kind: 'page', key: 'inventory-manage', label: 'sidebar.inventoryManage', icon: 'box-open', to: '/org/inventory/manage', visible: can(StationPermission.INVENTORY_CREATE)},
            {kind: 'page', key: 'inventory-storage', label: 'sidebar.inventoryStorage', icon: 'warehouse', to: '/org/inventory/storage', visible: can(StationPermission.INVENTORY_READ)},
            {kind: 'page', key: 'inventory-my', label: 'sidebar.myInventory', icon: 'boxes-stacked', to: '/org/inventory/my', visible: ({counts}) => counts.myInventoryCount > 0},
            {kind: 'page', key: 'inventory-members', label: 'sidebar.inventoryMembers', icon: 'users', to: '/org/inventory/members', visible: can(StationPermission.INVENTORY_READ)},
            {kind: 'page', key: 'inventory-assign', label: 'sidebar.inventoryAssign', icon: 'user-plus', to: '/org/inventory/assign', visible: can(StationPermission.INVENTORY_ASSIGN)},
            {
                kind: 'group', key: 'inventory-organisation', label: 'sidebar.inventoryOrganisation', icon: 'list-check',
                badge: ({counts, session}) => session.isModuleEnabled(StationModule.INVENTORY_MOVEMENTS) ? counts.openMovements : 0,
                children: [
                    {kind: 'page', key: 'inventory-movements', label: 'sidebar.inventoryMovements', icon: 'rotate', to: '/org/inventory/movements', badge: ({counts}) => counts.openMovements, visible: runs(StationModule.INVENTORY_MOVEMENTS)},
                    {kind: 'page', key: 'inventory-lost', label: 'sidebar.inventoryLost', icon: 'circle-question', to: '/org/inventory/lost', visible: can(StationPermission.INVENTORY_READ)},
                    {kind: 'page', key: 'inventory-damaged', label: 'sidebar.inventoryDamaged', icon: 'screwdriver-wrench', to: '/org/inventory/damaged', visible: canAny(StationPermission.INVENTORY_EDIT, StationPermission.INVENTORY_CHECK)},
                    {kind: 'page', key: 'inventory-procurement', label: 'sidebar.inventoryProcurement', icon: 'folder-plus', to: '/org/inventory/procurement', visible: both(runs(StationModule.INVENTORY_PROCUREMENT), can(StationPermission.INVENTORY_PROCUREMENT))},
                ],
            },
            {
                kind: 'group', key: 'inventory-checks', label: 'sidebar.inventoryCheck', icon: 'clipboard-check', prefix: ['/org/inventory/checks'], visible: both(runs(StationModule.INVENTORY_CHECKS), can(StationPermission.INVENTORY_CHECK)),
                children: [
                    {kind: 'page', key: 'inventory-check-member-overview', label: 'sidebar.inventoryCheckMember', icon: 'user-check', to: '/org/inventory/checks/member', visible: runs(StationModule.INVENTORY_MEMBER_CHECKS)},
                    {kind: 'page', key: 'inventory-check-container-overview', label: 'sidebar.inventoryCheckContainer', icon: 'box-open', to: '/org/inventory/checks/container', visible: runs(StationModule.INVENTORY_CONTAINER_CHECKS)},
                ],
            },
            {
                kind: 'group', key: 'inventory-settings', label: 'sidebar.inventorySettings', icon: 'gears',
                children: [
                    {kind: 'page', key: 'inventory-flows', label: 'sidebar.inventoryFlows', icon: 'diagram-project', to: '/org/inventory/flows', visible: both(runs(StationModule.INVENTORY_MOVEMENTS), can(StationPermission.INVENTORY_MANAGER))},
                    {kind: 'page', key: 'inventory-requirements', label: 'sidebar.inventoryRequirements', icon: 'clipboard-list', to: '/org/inventory/requirements', visible: can(StationPermission.INVENTORY_READ)},
                ],
            },
            {
                kind: 'group', key: 'inventory-lending-group', label: 'sidebar.inventoryLendingGroup', icon: 'handshake', badge: ({counts}) => counts.lendingRequests,
                visible: runs(StationModule.INVENTORY_LENDING),
                children: [
                    {
                        kind: 'page', key: 'inventory-lending', label: 'sidebar.inventoryLending', icon: 'handshake', to: '/org/inventory/lending', onboarding: 'nav.inventory.lending',
                        badge: ({counts}) => counts.lendingRequests,
                        visible: canAny(StationPermission.INVENTORY_READ, StationPermission.INVENTORY_LENDING_REQUEST, StationPermission.INVENTORY_LENDING_MANAGER),
                    },
                    {kind: 'page', key: 'inventory-lending-catalog', label: 'sidebar.inventoryLendingCatalog', icon: 'store', to: '/org/inventory/lending/catalog', visible: can(StationPermission.INVENTORY_LENDING_REQUEST)},
                    {
                        kind: 'page', key: 'inventory-lending-cart', label: 'sidebar.inventoryLendingCart', icon: 'cart-shopping', to: '/org/inventory/lending/cart',
                        badge: ({counts}) => counts.lendingCart,
                        visible: can(StationPermission.INVENTORY_LENDING_REQUEST),
                    },
                    {kind: 'page', key: 'inventory-lending-own', label: 'sidebar.inventoryLendingOwn', icon: 'box-open', to: '/org/inventory/lending/own', visible: can(StationPermission.INVENTORY_LENDING_MEMBER)},
                    {
                        kind: 'page', key: 'inventory-lending-own-cart', label: 'sidebar.inventoryLendingOwnCart', icon: 'basket-shopping', to: '/org/inventory/lending/own/cart',
                        paletteOnly: true, visible: can(StationPermission.INVENTORY_LENDING_MEMBER),
                    },
                    {
                        kind: 'page', key: 'inventory-lending-own-loans', label: 'sidebar.inventoryLendingOwnLoans', icon: 'receipt', to: '/org/inventory/lending/own/loans',
                        badge: ({counts}) => counts.ownLoans,
                        visible: both(can(StationPermission.INVENTORY_LENDING_MEMBER), ({counts}) => counts.ownLoans > 0),
                    },
                    {kind: 'page', key: 'inventory-lending-calendar', label: 'sidebar.inventoryLendingCalendar', icon: 'calendar-days', to: '/org/inventory/lending/calendar', visible: can(StationPermission.INVENTORY_LENDING_MANAGER)},
                    {
                        kind: 'group', key: 'inventory-lending-setup', label: 'sidebar.inventoryLendingSetup', icon: 'sliders',
                        visible: can(StationPermission.INVENTORY_LENDING_MANAGER),
                        children: [
                            {kind: 'page', key: 'inventory-lending-offer', label: 'sidebar.inventoryLendingOffer', icon: 'share-nodes', to: '/org/inventory/lending/offer'},
                            {
                                kind: 'page', key: 'inventory-lending-rental', label: 'sidebar.inventoryLendingRental', icon: 'store', to: '/org/inventory/lending/rental',
                                visible: runs(StationModule.INVENTORY_RENTAL),
                            },
                            {kind: 'page', key: 'inventory-lending-blocks', label: 'sidebar.inventoryLendingBlocks', icon: 'calendar-xmark', to: '/org/inventory/lending/blocks'},
                            {kind: 'page', key: 'inventory-lending-shares', label: 'sidebar.inventoryLendingShares', icon: 'list-check', to: '/org/inventory/lending/shares'},
                        ],
                    },
                ],
            },
        ],
    },
    {
        kind: 'group', key: 'attendance', label: 'sidebar.attendance', icon: 'clipboard-user', prefix: ['/org/attendance'], onboarding: 'nav.attendance',
        visible: context => context.session.hasAnyAttendancePermission() && runs(StationModule.ATTENDANCE)(context),
        children: [
            {kind: 'page', key: 'attendance-new', label: 'sidebar.newAttendance', icon: 'clipboard-user', to: '/org/attendance/new', visible: can(StationPermission.ATTENDANCE_EDIT)},
            {kind: 'page', key: 'attendance-past', label: 'sidebar.pastAttendance', icon: 'clock-rotate-left', to: '/org/attendance/past', visible: can(StationPermission.ATTENDANCE_READ)},
            {kind: 'page', key: 'attendance-report', label: 'sidebar.attendanceReport', icon: 'chart-line', to: '/org/attendance/report', visible: ({session}) => session.canExportAttendance()},
            {kind: 'page', key: 'station-attendance-config', label: 'sidebar.attendanceConfig', icon: 'gear', to: '/org/attendance/config', visible: can(StationPermission.ATTENDANCE_CONFIGURE)},
        ],
    },
    {
        kind: 'group', key: 'events-section', label: 'sidebar.events', icon: 'calendar-days', onboarding: 'nav.events.upcoming',
        visible: runs(StationModule.EVENTS),
        badge: ({counts}) => counts.pendingRegistrations + counts.openEvents,
        children: [
            {kind: 'page', key: 'events-upcoming', label: 'sidebar.nextEvents', icon: 'calendar-days', to: '/org/events/upcoming', onboarding: 'nav.events.upcoming', badge: ({counts}) => counts.openEvents},
            {kind: 'page', key: 'events-registrations', label: 'sidebar.pendingRegistrations', icon: 'clipboard-list', to: '/org/events/registrations', badge: ({counts}) => counts.pendingRegistrations, visible: ({session}) => session.hasPermission(StationPermission.EVENT_REGISTRATION) || session.managedEventCategoryIds().length > 0},
            {kind: 'page', key: 'events', label: 'sidebar.manageEvents', icon: 'gears', to: '/org/events', onboarding: 'nav.events', visible: ({session}) => session.canCreateEvents()},
            {kind: 'page', key: 'event-categories', label: 'sidebar.eventCategories', icon: 'folder-plus', to: '/org/events/categories', visible: can(StationPermission.EVENT_MANAGE_CATEGORY)},
            {kind: 'page', key: 'event-calendar-feeds', label: 'sidebar.eventCalendarFeeds', icon: 'calendar-plus', to: '/org/events/calendar-feeds', visible: can(StationPermission.EVENT_CALENDAR_FEEDS)},
            {kind: 'page', key: 'event-templates', label: 'sidebar.eventTemplates', icon: 'clipboard-list', to: '/org/events/templates', visible: can(StationPermission.EVENT_MANAGE_TEMPLATE)},
        ],
    },
    {
        kind: 'group', key: 'forms', label: 'sidebar.forms', icon: 'square-poll-vertical', onboarding: 'nav.forms', visible: runs(StationModule.FORMS),
        children: [
            {kind: 'page', key: 'forms-list', label: 'sidebar.formsList', icon: 'square-poll-vertical', to: '/org/forms'},
            {kind: 'page', key: 'forms-create', label: 'sidebar.formsCreate', icon: 'plus', to: '/org/forms/create', visible: can(StationPermission.POLL_CREATE)},
        ],
    },
    {kind: 'page', key: 'lost-and-found', label: 'sidebar.lostAndFound', icon: 'box-open', to: '/org/lost-and-found', badge: ({counts}) => counts.lostAndFoundPending, visible: runs(StationModule.LOST_AND_FOUND)},
    {
        kind: 'group', key: 'quiz-protocols', label: quizLabel, icon: 'graduation-cap', prefix: ['/org/quiz', '/org/protocols'], onboarding: 'nav.quiz',
        children: [
            {kind: 'group', key: 'quiz', label: 'sidebar.quiz', icon: 'graduation-cap', prefix: ['/org/quiz'], visible: runsQuiz, inline: quizFlat, children: QUIZ_PAGES},
            {kind: 'group', key: 'protocols', label: 'sidebar.protocolsGroup', icon: 'clipboard-list', prefix: ['/org/protocols'], visible: takesProtocols, inline: quizFlat, children: PROTOCOL_PAGES},
        ],
    },
    {
        kind: 'group', key: 'boards', label: 'sidebar.boards', icon: 'table-columns',
        visible: both(runs(StationModule.BOARDS), can(StationPermission.BOARD_USE)),
        children: [
            {kind: 'page', key: 'board-list', label: 'sidebar.boardList', icon: 'table-columns', to: '/org/boards'},
            boardPages,
            {kind: 'page', key: 'federated-boards', label: 'boards.federatedBoards', icon: 'globe', to: '/org/federation/boards'},
            {kind: 'page', key: 'board-manage', label: 'sidebar.boardManage', icon: 'gears', to: '/org/boards/manage', visible: can(StationPermission.BOARD_EDIT)},
        ],
    },
    {
        kind: 'group', key: 'procedures', label: 'sidebar.procedures', icon: 'list-check',
        badge: ({counts}) => counts.procedureCount,
        visible: context => runs(StationModule.PROCEDURES)(context) && (can(StationPermission.PROCEDURE_READ)(context) || context.counts.procedureCount > 0),
        children: [
            {kind: 'page', key: 'procedure-list', label: 'sidebar.procedureList', icon: 'list-check', to: '/org/procedures', badge: ({counts}) => counts.procedureCount},
            {kind: 'page', key: 'procedure-template-list', label: 'sidebar.procedureTemplates', icon: 'clipboard-list', to: '/org/procedures/templates', visible: can(StationPermission.PROCEDURE_MANAGER)},
        ],
    },
    {kind: 'page', key: 'checklist-list', label: 'sidebar.checklists', icon: 'list-check', to: '/org/checklist', visible: can(StationPermission.CHECKLIST_READ)},
    {kind: 'page', key: 'kb-browse', label: 'sidebar.knowledgeBase', icon: 'book-open', to: '/org/knowledge', onboarding: 'nav.knowledge', visible: runs(StationModule.KNOWLEDGE_BASE)},
    {kind: 'page', key: 'station-media', label: 'sidebar.media', icon: 'folder-open', to: '/org/media', visible: canBrowseMedia},
    {
        kind: 'group', key: 'pages', label: 'sidebar.pages', icon: 'file-lines',
        visible: either(can(StationPermission.PAGE_EDIT), can(StationPermission.STATION_GENERAL)),
        children: [
            {kind: 'page', key: 'pages-list', label: 'sidebar.pageList', icon: 'file-lines', to: '/org/pages', visible: can(StationPermission.PAGE_EDIT)},
            {kind: 'page', key: 'pages-forms', label: 'sidebar.pagesForms', icon: 'clipboard-list', to: '/org/pages/forms', visible: can(StationPermission.PAGE_EDIT)},
            {kind: 'page', key: 'pages-polls', label: 'sidebar.pagesPolls', icon: 'square-poll-vertical', to: '/org/pages/polls', visible: can(StationPermission.PAGE_EDIT)},
            {kind: 'page', key: 'pages-settings', label: 'sidebar.pagesSettings', icon: 'gear', to: '/org/pages/settings', onboarding: 'nav.pages.settings', visible: can(StationPermission.STATION_GENERAL)},
        ],
    },
    {
        kind: 'group', key: 'manage', label: 'sidebar.manage', icon: 'gears', prefix: ['/org/manage'], onboarding: 'nav.manage',
        visible: context => context.session.isManager() || managesChats(context),
        children: [
            {kind: 'page', key: 'station-manage', label: 'sidebar.general', icon: 'sliders', to: '/org/manage', onboarding: 'nav.manage', visible: can(StationPermission.STATION_GENERAL)},
            {kind: 'page', key: 'station-theme', label: 'sidebar.stationTheme', icon: 'palette', to: '/org/manage/theme', visible: can(StationPermission.STATION_LOOK_AND_FEEL)},
            {kind: 'page', key: 'station-mailing', label: 'sidebar.stationMailing', icon: 'envelope', to: '/org/manage/mailing', onboarding: 'nav.manage.mailing', visible: can(StationPermission.STATION_MAIL)},
            {kind: 'page', key: 'station-mail-import', label: 'sidebar.stationMailImport', icon: 'envelope-open-text', to: '/org/manage/mail-import', visible: both(can(StationPermission.STATION_MAIL), filesMail)},
            {kind: 'page', key: 'station-chats', label: 'sidebar.stationChats', icon: 'comments', to: '/org/manage/chats', visible: managesChats},
            {kind: 'page', key: 'station-modules', label: 'sidebar.stationModules', icon: 'puzzle-piece', to: '/org/manage/modules', visible: can(StationPermission.STATION_MODULES)},
            {kind: 'page', key: 'station-manage-cluster', label: 'sidebar.stationCluster', icon: 'sitemap', to: '/org/manage/cluster', visible: can(StationPermission.STATION_GENERAL)},
            {kind: 'page', key: 'station-import', label: 'sidebar.stationImport', icon: 'file-import', to: '/org/manage/import', visible: can(StationPermission.STATION_IMPORT_EXPORT)},
            {kind: 'page', key: 'station-storage-backend', label: 'sidebar.storageBackend', icon: 'hard-drive', to: '/org/manage/storage/backend', paletteOnly: true, visible: can(StationPermission.STATION_ADMINISTRATOR)},
            {kind: 'page', key: 'station-security', label: 'sidebar.stationSecurity', icon: 'shield', to: '/org/manage/security', visible: can(StationPermission.STATION_ADMINISTRATOR)},
        ],
    },
    {
        kind: 'group', key: 'station-monitoring', label: 'sidebar.monitoring', icon: 'chart-line',
        visible: either(either(stationAdmin, managesChatReports), readsStatistics),
        children: [
            {kind: 'page', key: 'station-traffic', label: 'sidebar.stationTraffic', icon: 'tower-broadcast', to: '/org/monitoring/traffic', visible: stationAdmin},
            {kind: 'page', key: 'station-insights', label: 'sidebar.stationInsights', icon: 'chart-pie', to: '/org/monitoring/insights', visible: stationAdmin},
            {kind: 'page', key: 'station-feeds', label: 'sidebar.stationFeeds', icon: 'rss', to: '/org/monitoring/feeds', visible: stationAdmin},
            {kind: 'page', key: 'station-storage', label: 'sidebar.storage', icon: 'hard-drive', to: '/org/monitoring/storage', visible: stationAdmin},
            {kind: 'page', key: 'message-reports', label: 'sidebar.messageReports', icon: 'flag', to: '/org/messages/reports', visible: managesChatReports},
            {kind: 'page', key: 'station-statistics', label: 'sidebar.statistics', icon: 'chart-line', to: '/org/monitoring/statistics', visible: readsStatistics},
        ],
    },
    {
        kind: 'group', key: 'federation', label: 'sidebar.federation', icon: 'arrow-right-arrow-left',
        visible: ({session}) => session.canManageFederation(),
        badge: ({counts}) => counts.federationRequests,
        children: [
            {kind: 'page', key: 'station-federation', label: 'sidebar.federationPartners', icon: 'handshake', to: '/org/federate', onboarding: 'nav.federation', badge: ({counts}) => counts.federationRequests},
            {kind: 'page', key: 'station-federation-groups', label: 'sidebar.federationGroups', icon: 'people-group', to: '/org/federate/groups'},
            {kind: 'page', key: 'station-discovery', label: 'sidebar.discovery', icon: 'compass', to: '/org/federate/discovery'},
        ],
    },
]
