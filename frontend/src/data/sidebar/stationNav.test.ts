/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {StationModule, StationPermission, type FinanceRoles, type SidebarCounts} from '@/api/generated/schema'
import {STATION_NAV, type StationNavContext} from '@/data/sidebar/stationNav'
import type {NavNode} from '@/data/sidebar/navTypes'
import {navPages, resolveNav} from '@/util/navTree'

const NO_FINANCE_ROLES: FinanceRoles = {readsAccount: false, readsStationAccount: false, keepsBooks: false, ownsBudget: false, readsBudgetPlan: false, keepsFundBooks: false, sortsInbox: false, worksReimbursements: false}

/**
 * The station sidebar for one reader: what they may reach is there, and nothing else.
 */
describe('STATION_NAV', () => {
    function readerWith(
        permissions: string[],
        modules: string[] = Object.values(StationModule),
        messagesEnabled = true,
        managedCategories: number[] = [],
        counts: Partial<SidebarCounts> = {},
        finance: Partial<FinanceRoles> = {},
    ): StationNavContext {
        const session = {
            hasPermission: (permission: string) => permissions.includes(permission),
            managedEventCategoryIds: () => managedCategories,
            canCreateEvents: () => permissions.includes(StationPermission.EVENT_EDIT) || managedCategories.length > 0,
            isModuleEnabled: (module: string) => modules.includes(module),
            canTestProtocol: () => permissions.includes(StationPermission.PROTOCOL_TESTER),
            isManager: () => permissions.includes(StationPermission.STATION_ADMINISTRATOR),
            hasAnyMemberPermission: () => permissions.some(permission => permission.startsWith('MEMBER_')),
            sessionInfo: {value: {setupCompletedAt: '2026-01-01T00:00:00Z', messagesEnabled, finance: {...NO_FINANCE_ROLES, ...finance}}},
        }
        const everythingElse = new Proxy(session, {get: (target, name) => name in target ? target[name as keyof typeof target] : () => false})
        return {
            session: everythingElse as unknown as StationNavContext['session'],
            counts: new Proxy(counts, {get: (target, name) => target[name as keyof SidebarCounts] ?? 0}) as SidebarCounts,
            boards: [],
            boardBookmarks: [],
            setupSteps: [],
        }
    }

    function section(nodes: NavNode[], key: string) {
        return nodes.find(node => node.key === key)
    }

    function nav(permissions: string[], modules?: string[]) {
        return resolveNav(STATION_NAV, readerWith(permissions, modules), key => key)
    }

    describe('onboarding marks', () => {
        it('names the marks of the pages under a section, for the guide to point at it while it is shut', () => {
            const members = section(nav([StationPermission.MEMBER_EDIT, StationPermission.MEMBER_MANAGE_GROUP]), 'members')

            expect(members?.kind === 'group' && members.holds).toEqual(['nav.members.create', 'nav.members.groups'])
        })
    })

    describe('documents', () => {
        function documentPages(permissions: string[], counts: Partial<SidebarCounts> = {}) {
            const reader = readerWith(permissions, undefined, true, [], counts)
            return navPages([section(resolveNav(STATION_NAV, reader, key => key), 'documents')!]).map(page => page.to)
        }

        it('leads a member without rights to their own documents alone while nothing is offered to create', () => {
            expect(documentPages([])).toEqual(['/org/documents'])
        })

        it('leads to creating documents where something is offered for the reader or a member in their care', () => {
            expect(documentPages([], {selfServiceDocuments: 1})).toEqual(['/org/documents', '/org/documents/self-service'])
        })

        it('groups the store with the generated documents, and the templates with headers, footers, fonts and the page', () => {
            const documents = section(nav([StationPermission.DOCUMENT_READ_MEMBER, StationPermission.DOCUMENT_TEMPLATE_EDIT]), 'documents')
            const groups = documents?.kind === 'group' ? documents.children.filter(child => child.kind === 'group') : []

            expect(groups.map(group => [group.key, navPages([group]).map(page => page.to)])).toEqual([
                ['documents-archive', ['/org/documents/store', '/org/documents/generated']],
                ['documents-design', [
                    '/org/documents/templates', '/org/documents/letterheads', '/org/documents/fonts',
                    '/org/documents/page-defaults',
                ]],
            ])
        })

        it('shows the store and the generated documents to whoever reads them', () => {
            expect(documentPages([StationPermission.DOCUMENT_READ, StationPermission.DOCUMENT_READ_MEMBER])).toEqual([
                '/org/documents', '/org/documents/store', '/org/documents/generated',
            ])
        })

        it('opens the store to whoever reads member documents alone', () => {
            expect(documentPages([StationPermission.DOCUMENT_READ_MEMBER])).toEqual([
                '/org/documents', '/org/documents/store', '/org/documents/generated',
            ])
        })

        it('shows templates, headers and footers, fonts and the page for new templates to whoever writes templates', () => {
            expect(documentPages([StationPermission.DOCUMENT_TEMPLATE_EDIT])).toEqual([
                '/org/documents', '/org/documents/templates', '/org/documents/letterheads', '/org/documents/fonts',
                '/org/documents/page-defaults',
            ])
        })
    })

    describe('pages', () => {
        function pages(permissions: string[]) {
            const found = section(nav(permissions), 'pages')
            return found ? navPages([found]).map(page => page.to) : []
        }

        it('shows the settings of the public site to whoever may change the general settings, without the page list', () => {
            expect(pages([StationPermission.STATION_GENERAL])).toEqual(['/org/pages/settings'])
        })

        it('shows the page list, forms and polls to page editors, without the settings', () => {
            expect(pages([StationPermission.PAGE_EDIT])).toEqual(['/org/pages', '/org/pages/forms', '/org/pages/polls'])
        })
    })

    describe('federation', () => {
        it('counts open partner requests on the partners, and keeps no settings there', () => {
            const context = readerWith([], undefined, true, [], {federationRequests: 2})
            const session = new Proxy(context.session, {get: (target, name) =>
                name === 'canManageFederation' ? () => true : target[name as keyof typeof target]})
            const federation = section(resolveNav(STATION_NAV, {...context, session}, key => key), 'federation')
            const children = federation?.kind === 'group' ? federation.children : []

            expect(children.find(child => child.key === 'station-federation')?.badge).toBe(2)
            expect(navPages(children).map(page => page.to)).not.toContain('/org/federate/settings')
        })
    })

    describe('finance', () => {
        function financePages(permissions: string[], finance: Partial<FinanceRoles> = {}, modules?: string[]) {
            const found = section(resolveNav(STATION_NAV, readerWith(permissions, modules, true, [], {}, finance), key => key), 'finance')
            return found ? navPages([found]).map(page => page.to) : []
        }

        it('counts what waits in the finances on the overview, the invoices and the reimbursements', () => {
            const counts = {financeOwn: 1, financeInvoices: 2, financeReimbursements: 3}
            const finance = section(resolveNav(STATION_NAV, readerWith([], undefined, true, [], counts, {sortsInbox: true, worksReimbursements: true}), key => key), 'finance')
            const badges = (nodes: NavNode[]): [string, number][] => nodes.flatMap(node =>
                [[node.key, node.badge] as [string, number], ...badges(node.kind === 'group' ? node.children : [])])

            expect(finance?.badge).toBe(6)
            expect(Object.fromEntries(badges(finance?.kind === 'group' ? finance.children : []))).toMatchObject({
                'finance-overview': 1, 'finance-bookkeeping': 5, 'finance-invoices': 2, 'finance-reimbursements': 3,
            })
        })

        it('leads a member without a role in the finances to their own finances only', () => {
            expect(financePages([])).toEqual(['/org/finance'])
        })

        it('adds the budget plan for whoever it shows anything', () => {
            expect(financePages([], {readsBudgetPlan: true})).toEqual(['/org/finance', '/org/finance/budgets'])
        })

        it('adds the accounts for a reader of a shared account, and not the dues of the station', () => {
            expect(financePages([], {readsAccount: true, readsBudgetPlan: true})).toEqual(['/org/finance', '/org/finance/budgets', '/org/finance/accounts'])
        })

        it('adds the dues for a reader of an account of the station', () => {
            expect(financePages([], {readsAccount: true, readsStationAccount: true, readsBudgetPlan: true})).toEqual([
                '/org/finance', '/org/finance/budgets', '/org/finance/accounts', '/org/finance/dues',
            ])
        })

        it('leads whoever keeps the books of an account of the station everywhere but the setup', () => {
            expect(financePages([], {readsAccount: true, readsStationAccount: true, keepsBooks: true, readsBudgetPlan: true, sortsInbox: true, worksReimbursements: true})).toEqual([
                '/org/finance', '/org/finance/budgets', '/org/finance/accounts', '/org/finance/invoices', '/org/finance/reimbursements',
                '/org/finance/dues', '/org/finance/documents', '/org/finance/address-book',
            ])
        })

        it('leads whoever keeps the books of one fund only to its invoices, reimbursements and dues, not the pages of whole accounts', () => {
            expect(financePages([], {readsAccount: true, readsStationAccount: true, keepsFundBooks: true, readsBudgetPlan: true, worksReimbursements: true})).toEqual([
                '/org/finance', '/org/finance/budgets', '/org/finance/accounts', '/org/finance/invoices', '/org/finance/reimbursements',
                '/org/finance/dues',
            ])
        })

        it('leads whoever sets up the finances to the plan, the accounts, the inbox, the reimbursements to sort and the setup', () => {
            expect(financePages([StationPermission.FINANCE_MANAGER], {readsBudgetPlan: true, sortsInbox: true, worksReimbursements: true})).toEqual([
                '/org/finance', '/org/finance/budgets', '/org/finance/accounts', '/org/finance/invoices', '/org/finance/reimbursements',
                '/org/finance/setup',
            ])
        })

        it('leaves the subgroups out where none of their pages is left', () => {
            const finance = section(resolveNav(STATION_NAV, readerWith([], undefined, true, [], {}, {readsBudgetPlan: true}), key => key), 'finance')

            expect(finance?.kind === 'group' && finance.children.map(child => child.key)).toEqual(['finance-overview', 'finance-budgets'])
        })

        it('is gone while the station runs no finances', () => {
            const others = Object.values(StationModule).filter(module => module !== StationModule.FINANCE)

            expect(financePages([StationPermission.FINANCE_MANAGER], {readsBudgetPlan: true}, others)).toEqual([])
        })
    })

    /**
     * A member who may neither write a test sheet nor sit one was once shown a section called
     * "Quiz & Prüfungen" with an empty "Prüfungen" heading. For them the tests are not there at all.
     */
    describe('quiz and tests', () => {
        it('names both halves and splits them for somebody who has both', () => {
            const quiz = section(nav([StationPermission.PROTOCOL_CREATE]), 'quiz-protocols')

            expect(quiz?.label).toBe('sidebar.quizAndProtocols')
            expect(quiz?.kind === 'group' && quiz.children.map(child => child.kind === 'group' && child.inline)).toEqual([false, false])
        })

        it('leaves the tests out for somebody who has nothing to do with them', () => {
            const quiz = section(nav([]), 'quiz-protocols')

            expect(quiz?.label).toBe('sidebar.quiz')
            expect(navPages([quiz!]).some(page => page.to.startsWith('/org/protocols'))).toBe(false)
        })

        it('is not there at a station that runs neither', () => {
            expect(section(nav([StationPermission.PROTOCOL_CREATE], []), 'quiz-protocols')).toBeUndefined()
        })
    })

    it('keeps pages reached from inside others out of the listing but in the palette', () => {
        const manage = section(nav([StationPermission.STATION_ADMINISTRATOR]), 'manage')

        expect(navPages([manage!]).find(page => page.to === '/org/manage/storage/backend')?.paletteOnly).toBe(true)
    })

    describe('one kind per entry', () => {
        it('opens a section on its first page, which is the page the section is about', () => {
            const members = section(nav([StationPermission.MEMBER_LIST, StationPermission.MEMBER_READ, StationPermission.MEMBER_EDIT]), 'members')

            expect(members?.kind).toBe('group')
            expect(members?.to).toBe('/org/members/list')
            expect(members?.kind === 'group' && members.children[0]?.label).toBe('sidebar.memberList')
        })

        it('shows the member list to a reader who may only list members', () => {
            const members = section(nav([StationPermission.MEMBER_LIST]), 'members')

            expect(members?.to).toBe('/org/members/list')
        })

        it('opens the first page the reader may see when the landing page is not theirs', () => {
            const members = section(nav([StationPermission.MEMBER_EDIT]), 'members')

            expect(members?.to).toBe('/org/members/create')
        })

        it('turns a section left with only its landing page into a page under the section name', () => {
            const forms = section(nav([]), 'forms')

            expect(forms).toMatchObject({kind: 'page', label: 'sidebar.forms', to: '/org/forms'})
        })

        it('keeps a section that has more than its landing page', () => {
            expect(section(nav([StationPermission.POLL_CREATE]), 'forms')?.kind).toBe('group')
        })
    })

    describe('parts of the inventory', () => {
        function inventoryPages(modules: string[]) {
            const keeper = [
                StationPermission.INVENTORY_READ, StationPermission.INVENTORY_MANAGER, StationPermission.INVENTORY_PROCUREMENT,
                StationPermission.INVENTORY_CHECK, StationPermission.INVENTORY_LENDING_MANAGER,
            ]
            const inventory = section(nav(keeper, modules), 'inventory')
            return inventory ? navPages([inventory]).map(page => page.to) : []
        }

        it('shows every part while every part is on', () => {
            const pages = inventoryPages(Object.values(StationModule))

            expect(pages).toEqual(expect.arrayContaining([
                '/org/inventory/movements', '/org/inventory/procurement', '/org/inventory/checks/member', '/org/inventory/lending',
            ]))
        })

        it('leaves out a part that is switched off and keeps the rest of the inventory', () => {
            const on = Object.values(StationModule).filter(module => module !== StationModule.INVENTORY_MOVEMENTS && module !== StationModule.INVENTORY_LENDING)
            const pages = inventoryPages(on)

            expect(pages).not.toContain('/org/inventory/movements')
            expect(pages).not.toContain('/org/inventory/flows')
            expect(pages).not.toContain('/org/inventory/lending')
            expect(pages).toContain('/org/inventory/procurement')
            expect(pages).toContain('/org/inventory')
        })
    })

    describe('appointments', () => {
        function eventPages(permissions: string[], managedCategories: number[] = []) {
            const nodes = resolveNav(STATION_NAV, readerWith(permissions, undefined, true, managedCategories), key => key)
            const events = section(nodes, 'events-section')
            return events ? navPages([events]).map(page => page.to) : []
        }

        it('shows the dashboard and the sign-ups to whoever edits and decides every appointment', () => {
            const pages = eventPages([StationPermission.EVENT_EDIT, StationPermission.EVENT_REGISTRATION])

            expect(pages).toEqual(expect.arrayContaining(['/org/events', '/org/events/registrations']))
        })

        it('shows the dashboard and the sign-ups to a manager of a category without either right', () => {
            const pages = eventPages([], [4])

            expect(pages).toEqual(expect.arrayContaining(['/org/events', '/org/events/registrations']))
            expect(pages).not.toContain('/org/events/categories')
        })

        it('leaves both out for a member who runs no appointment', () => {
            const pages = eventPages([])

            expect(pages).not.toContain('/org/events')
            expect(pages).not.toContain('/org/events/registrations')
        })
    })

    describe('station chats', () => {
        const manager = [StationPermission.MESSAGE_CHAT_EDIT, StationPermission.MESSAGE_CHAT_MODERATE]

        function managePages(nodes: NavNode[]) {
            const manage = section(nodes, 'manage')
            return manage ? navPages([manage]).map(page => page.to) : []
        }

        it('sit in the station management for whoever handles them, even without any other right there', () => {
            expect(managePages(nav(manager))).toEqual(['/org/manage/chats'])
        })

        function monitoringPages(nodes: NavNode[]) {
            const monitoring = section(nodes, 'station-monitoring')
            return monitoring ? navPages([monitoring]).map(page => page.to) : []
        }

        it('put the reported messages under monitoring, without the station figures for a chat manager', () => {
            expect(monitoringPages(nav(manager))).toEqual(['/org/messages/reports'])
            expect(section(nav(manager), 'message-reports'), 'no longer a page of its own').toBeUndefined()
        })

        it('keep the station figures beside the reports for an administrator', () => {
            expect(monitoringPages(nav([StationPermission.STATION_ADMINISTRATOR, ...manager])))
                .toEqual(expect.arrayContaining(['/org/monitoring/traffic', '/org/messages/reports']))
        })

        it('show only the chats to whoever may edit them but not moderate', () => {
            const editor = nav([StationPermission.MESSAGE_CHAT_EDIT])

            expect(managePages(editor)).toEqual(['/org/manage/chats'])
            expect(monitoringPages(editor)).toEqual([])
        })

        it('show only the reported messages to whoever moderates but may not edit the chats', () => {
            const moderator = nav([StationPermission.MESSAGE_CHAT_MODERATE])

            expect(managePages(moderator)).toEqual([])
            expect(monitoringPages(moderator)).toEqual(['/org/messages/reports'])
        })

        it('are gone once the instance turned messages off', () => {
            const off = resolveNav(STATION_NAV, readerWith(manager, undefined, false), key => key)

            expect(managePages(off)).toEqual([])
            expect(monitoringPages(off)).toEqual([])
        })

        it('stand among the other management pages for a station manager', () => {
            expect(managePages(nav([StationPermission.STATION_GENERAL, ...manager]))).toContain('/org/manage/chats')
        })
    })
    describe('absences', () => {
        function absencesShown(modules: string[]) {
            const profile = section(nav([], modules), 'profile-section')
            return navPages([profile!]).some(page => page.to === '/org/profile/absences')
        }

        it('are there while appointments or attendance run', () => {
            const withoutEvents = Object.values(StationModule).filter(module => module !== StationModule.EVENTS)

            expect(absencesShown(Object.values(StationModule))).toBe(true)
            expect(absencesShown(withoutEvents)).toBe(true)
        })

        it('are gone once neither appointments nor attendance run', () => {
            const neither = Object.values(StationModule)
                .filter(module => module !== StationModule.EVENTS && module !== StationModule.ATTENDANCE)

            expect(absencesShown(neither)).toBe(false)
        })
    })
    describe('mail import', () => {
        function mailImportShown(modules: string[]) {
            const manage = section(nav([StationPermission.STATION_ADMINISTRATOR, StationPermission.STATION_MAIL], modules), 'manage')
            return manage !== undefined && navPages([manage]).some(page => page.to === '/org/manage/mail-import')
        }

        function without(...off: string[]) {
            return Object.values(StationModule).filter(module => !off.includes(module))
        }

        it('is there while the documents or the finances run, since a rule files into either', () => {
            expect(mailImportShown(Object.values(StationModule))).toBe(true)
            expect(mailImportShown(without(StationModule.DOCUMENTS))).toBe(true)
            expect(mailImportShown(without(StationModule.FINANCE))).toBe(true)
        })

        it('is gone once neither the documents nor the finances run', () => {
            expect(mailImportShown(without(StationModule.DOCUMENTS, StationModule.FINANCE))).toBe(false)
        })
    })
})
