/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {StationModule, StationPermission, type SidebarCounts} from '@/api/generated/schema'
import {STATION_NAV, type StationNavContext} from '@/data/sidebar/stationNav'
import type {NavNode} from '@/data/sidebar/navTypes'
import {navPages, resolveNav} from '@/util/navTree'

/**
 * The station sidebar for one reader: what they may reach is there, and nothing else.
 */
describe('STATION_NAV', () => {
    function readerWith(
        permissions: string[],
        modules: string[] = Object.values(StationModule),
        messagesEnabled = true,
        managedCategories: number[] = [],
    ): StationNavContext {
        const session = {
            hasPermission: (permission: string) => permissions.includes(permission),
            managedEventCategoryIds: () => managedCategories,
            canCreateEvents: () => permissions.includes(StationPermission.EVENT_EDIT) || managedCategories.length > 0,
            isModuleEnabled: (module: string) => modules.includes(module),
            canTestProtocol: () => permissions.includes(StationPermission.PROTOCOL_TESTER),
            isManager: () => permissions.includes(StationPermission.STATION_ADMINISTRATOR),
            hasAnyMemberPermission: () => permissions.some(permission => permission.startsWith('MEMBER_')),
            sessionInfo: {value: {setupCompletedAt: '2026-01-01T00:00:00Z', messagesEnabled}},
        }
        const everythingElse = new Proxy(session, {get: (target, name) => name in target ? target[name as keyof typeof target] : () => false})
        return {
            session: everythingElse as unknown as StationNavContext['session'],
            counts: new Proxy({}, {get: () => 0}) as SidebarCounts,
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
        function documentPages(permissions: string[]) {
            return navPages([section(nav(permissions), 'documents')!]).map(page => page.to)
        }

        it('leads a member without rights to their own documents and to creating documents for themselves', () => {
            expect(documentPages([])).toEqual(['/station/documents', '/station/documents/self-service'])
        })

        it('shows the store and the generated documents to whoever reads them', () => {
            expect(documentPages([StationPermission.DOCUMENT_READ, StationPermission.DOCUMENT_READ_MEMBER])).toEqual([
                '/station/documents', '/station/documents/self-service', '/station/documents/store', '/station/documents/generated',
            ])
        })

        it('opens the store to whoever reads member documents alone', () => {
            expect(documentPages([StationPermission.DOCUMENT_READ_MEMBER])).toEqual([
                '/station/documents', '/station/documents/self-service', '/station/documents/store', '/station/documents/generated',
            ])
        })

        it('shows templates and fonts to whoever writes templates', () => {
            expect(documentPages([StationPermission.DOCUMENT_TEMPLATE_EDIT])).toEqual([
                '/station/documents', '/station/documents/self-service', '/station/documents/templates', '/station/documents/fonts',
            ])
        })
    })

    describe('finance', () => {
        function financePages(permissions: string[], modules?: string[]) {
            const finance = section(nav(permissions, modules), 'finance')
            return finance ? navPages([finance]).map(page => page.to) : []
        }

        it('leads every member to their own finances, the accounts they reach, the budget plan and the address book', () => {
            expect(financePages([])).toEqual(['/station/finance', '/station/finance/accounts', '/station/finance/invoices', '/station/finance/reimbursements', '/station/finance/dues', '/station/finance/documents', '/station/finance/budgets', '/station/finance/address-book'])
        })

        it('adds the setup for whoever sets up the finances', () => {
            expect(financePages([StationPermission.FINANCE_MANAGER])).toEqual([
                '/station/finance', '/station/finance/accounts', '/station/finance/invoices', '/station/finance/reimbursements', '/station/finance/dues', '/station/finance/documents', '/station/finance/budgets', '/station/finance/address-book', '/station/finance/setup',
            ])
        })

        it('is gone while the station runs no finances', () => {
            const others = Object.values(StationModule).filter(module => module !== StationModule.FINANCE)

            expect(financePages([StationPermission.FINANCE_MANAGER], others)).toEqual([])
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
            expect(navPages([quiz!]).some(page => page.to.startsWith('/station/protocols'))).toBe(false)
        })

        it('is not there at a station that runs neither', () => {
            expect(section(nav([StationPermission.PROTOCOL_CREATE], []), 'quiz-protocols')).toBeUndefined()
        })
    })

    it('keeps pages reached from inside others out of the listing but in the palette', () => {
        const manage = section(nav([StationPermission.STATION_ADMINISTRATOR]), 'manage')

        expect(navPages([manage!]).find(page => page.to === '/station/manage/storage/backend')?.paletteOnly).toBe(true)
    })

    describe('one kind per entry', () => {
        it('opens a section on its first page, which is the page the section is about', () => {
            const members = section(nav([StationPermission.MEMBER_READ, StationPermission.MEMBER_EDIT]), 'members')

            expect(members?.kind).toBe('group')
            expect(members?.to).toBe('/station/members/list')
            expect(members?.kind === 'group' && members.children[0]?.label).toBe('sidebar.memberList')
        })

        it('opens the first page the reader may see when the landing page is not theirs', () => {
            const members = section(nav([StationPermission.MEMBER_EDIT]), 'members')

            expect(members?.to).toBe('/station/members/create')
        })

        it('turns a section left with only its landing page into a page under the section name', () => {
            const forms = section(nav([]), 'forms')

            expect(forms).toMatchObject({kind: 'page', label: 'sidebar.forms', to: '/station/forms'})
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
                '/station/inventory/movements', '/station/inventory/procurement', '/station/inventory/checks/member', '/station/inventory/lending',
            ]))
        })

        it('leaves out a part that is switched off and keeps the rest of the inventory', () => {
            const on = Object.values(StationModule).filter(module => module !== StationModule.INVENTORY_MOVEMENTS && module !== StationModule.INVENTORY_LENDING)
            const pages = inventoryPages(on)

            expect(pages).not.toContain('/station/inventory/movements')
            expect(pages).not.toContain('/station/inventory/flows')
            expect(pages).not.toContain('/station/inventory/lending')
            expect(pages).toContain('/station/inventory/procurement')
            expect(pages).toContain('/station/inventory')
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

            expect(pages).toEqual(expect.arrayContaining(['/station/events', '/station/events/registrations']))
        })

        it('shows the dashboard and the sign-ups to a manager of a category without either right', () => {
            const pages = eventPages([], [4])

            expect(pages).toEqual(expect.arrayContaining(['/station/events', '/station/events/registrations']))
            expect(pages).not.toContain('/station/events/categories')
        })

        it('leaves both out for a member who runs no appointment', () => {
            const pages = eventPages([])

            expect(pages).not.toContain('/station/events')
            expect(pages).not.toContain('/station/events/registrations')
        })
    })

    describe('station chats', () => {
        const manager = [StationPermission.MESSAGE_CHAT_EDIT, StationPermission.MESSAGE_CHAT_MODERATE]

        function managePages(nodes: NavNode[]) {
            const manage = section(nodes, 'manage')
            return manage ? navPages([manage]).map(page => page.to) : []
        }

        it('sit in the station management for whoever handles them, even without any other right there', () => {
            expect(managePages(nav(manager))).toEqual(['/station/manage/chats'])
        })

        function monitoringPages(nodes: NavNode[]) {
            const monitoring = section(nodes, 'station-monitoring')
            return monitoring ? navPages([monitoring]).map(page => page.to) : []
        }

        it('put the reported messages under monitoring, without the station figures for a chat manager', () => {
            expect(monitoringPages(nav(manager))).toEqual(['/station/messages/reports'])
            expect(section(nav(manager), 'message-reports'), 'no longer a page of its own').toBeUndefined()
        })

        it('keep the station figures beside the reports for an administrator', () => {
            expect(monitoringPages(nav([StationPermission.STATION_ADMINISTRATOR, ...manager])))
                .toEqual(expect.arrayContaining(['/station/monitoring/traffic', '/station/messages/reports']))
        })

        it('show only the chats to whoever may edit them but not moderate', () => {
            const editor = nav([StationPermission.MESSAGE_CHAT_EDIT])

            expect(managePages(editor)).toEqual(['/station/manage/chats'])
            expect(monitoringPages(editor)).toEqual([])
        })

        it('show only the reported messages to whoever moderates but may not edit the chats', () => {
            const moderator = nav([StationPermission.MESSAGE_CHAT_MODERATE])

            expect(managePages(moderator)).toEqual([])
            expect(monitoringPages(moderator)).toEqual(['/station/messages/reports'])
        })

        it('are gone once the instance turned messages off', () => {
            const off = resolveNav(STATION_NAV, readerWith(manager, undefined, false), key => key)

            expect(managePages(off)).toEqual([])
            expect(monitoringPages(off)).toEqual([])
        })

        it('stand among the other management pages for a station manager', () => {
            expect(managePages(nav([StationPermission.STATION_GENERAL, ...manager]))).toContain('/station/manage/chats')
        })
    })
    describe('absences', () => {
        function absencesShown(modules: string[]) {
            const profile = section(nav([], modules), 'profile-section')
            return navPages([profile!]).some(page => page.to === '/station/profile/absences')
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
            return manage !== undefined && navPages([manage]).some(page => page.to === '/station/manage/mail-import')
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
