/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import NotificationsSection from './NotificationsSection.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import type {SettingsResponse} from '@/api/generated/schema'

/**
 * The notification switches of a member's settings.
 *
 * <p>The page sends back every type it switched, and the server refuses a save naming a type it no
 * longer knows. A row for such a type once made every later save of the page fail, so a row is
 * offered only for a type the server reported.
 */
describe('NotificationsSection', () => {
    const settings: SettingsResponse = {
        darkMode: 'system',
        feel: 'default',
        theme: 'default',
        emailEnabled: true,
        mailConfigured: true,
        mailProviders: [{type: 'SMTP', name: 'Beispiel Mail GmbH', url: ''}],
        notifications: {
            NEW_NEWS: {app: true, email: false, feed: true, push: true},
            EXPIRY_REMINDER: {app: true, email: false, feed: true, push: true},
        },
    }

    it('offers a switch only for the types the server reported', async () => {
        const view = mount(NotificationsSection, {props: {settings}})

        const switched = new Set<string>()
        const toggles = view.findAllComponents(ToggleInput)
        for (const toggle of toggles.slice(1)) {
            toggle.vm.$emit('update:modelValue', false)
        }
        for (const [type] of view.emitted('toggleApp') ?? []) switched.add(String(type))
        for (const [type] of view.emitted('toggleFeed') ?? []) switched.add(String(type))

        expect([...switched].sort()).toEqual(['EXPIRY_REMINDER', 'NEW_NEWS'])
    })

    it('offers new reimbursements as a switch, but not the answers on a member\'s own reimbursement', () => {
        const view = mount(NotificationsSection, {
            props: {
                settings: {
                    ...settings,
                    notifications: {
                        FINANCE_REIMBURSEMENT_SUBMITTED: {app: true, email: false, feed: true, push: true},
                        FINANCE_REIMBURSEMENT_REJECTED: {app: true, email: false, feed: true, push: true},
                    },
                },
            },
        })

        expect(view.text()).toContain('Neue Erstattungen')
        expect(view.find('[data-testid="email-toggle-FINANCE_REIMBURSEMENT_SUBMITTED"]').exists()).toBe(true)
        expect(view.find('[data-testid="email-toggle-FINANCE_REIMBURSEMENT_REJECTED"]').exists()).toBe(false)
    })

    it('names every provider the mail may go through, the type where no name was given', () => {
        const view = mount(NotificationsSection, {
            props: {
                settings: {
                    ...settings,
                    mailProviders: [
                        {type: 'SMTP', name: 'Wache Mail', url: 'https://wache.example/privacy'},
                        {type: 'BREVO', name: '', url: ''},
                    ],
                },
            },
        })

        const items = view.findAll('ol li').map(item => item.text())
        expect(items).toHaveLength(2)
        expect(items[0]).toContain('Wache Mail')
        expect(items[1]).toContain('Brevo')
        expect(view.find('ol a').attributes('href')).toBe('https://wache.example/privacy')
        expect(view.text()).toContain('„Wache Mail", „Brevo"')
        expect(view.text()).not.toContain('Unbekannt')
    })

    it('shows the push column only while the instance pushes, and asks for a type shown in Ember', async () => {
        expect(mount(NotificationsSection, {props: {settings}}).find('[data-testid="push-toggle-NEW_NEWS"]').exists())
            .toBe(false)

        const view = mount(NotificationsSection, {
            props: {
                pushAvailable: true,
                settings: {...settings, notifications: {...settings.notifications, EXPIRY_REMINDER: {app: false, email: false, feed: true, push: true}}},
            },
        })
        const news = view.get('[data-testid="push-toggle-NEW_NEWS"]')
        news.findComponent(ToggleInput).vm.$emit('update:modelValue', false)

        expect(view.emitted('togglePush')?.[0]).toEqual(['NEW_NEWS'])
        expect(view.get('[data-testid="push-toggle-EXPIRY_REMINDER"]').findComponent(ToggleInput).props('disabled'),
            'nothing to push where Ember shows nothing').toBe(true)
    })

    it('leaves out the mail switch and the mail column where the station sends no mail, and says so', () => {
        const view = mount(NotificationsSection, {props: {settings: {...settings, mailConfigured: false, mailProviders: []}}})

        expect(view.find('[data-testid="mail-switch"]').exists()).toBe(false)
        expect(view.find('[data-testid="email-toggle-NEW_NEWS"]').exists()).toBe(false)
        expect(view.get('[data-testid="mail-not-configured"]').text())
            .toContain('Benachrichtigungen nicht per E-Mail zugestellt werden')
        expect(view.findAllComponents(ToggleInput)).toHaveLength(4)
    })

    it('offers the mail switch and the mail column where the station sends mail', () => {
        const view = mount(NotificationsSection, {props: {settings}})

        expect(view.find('[data-testid="mail-switch"]').exists()).toBe(true)
        expect(view.find('[data-testid="email-toggle-NEW_NEWS"]').exists()).toBe(true)
        expect(view.find('[data-testid="mail-not-configured"]').exists()).toBe(false)
    })
})
