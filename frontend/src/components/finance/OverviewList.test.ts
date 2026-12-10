/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {h} from 'vue'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import OverviewList from './OverviewList.vue'

interface Entry {
    id: number
    name: string
}

const ENTRIES: Entry[] = [{id: 1, name: 'Erster'}, {id: 2, name: 'Zweiter'}]

async function list(allHref?: string) {
    return mountSuspended(OverviewList<Entry>, {
        props: {
            title: 'Offen', summary: 'Offen: 2', items: ENTRIES, itemKey: (entry: Entry) => entry.id,
            href: (entry: Entry) => `/station/finance/things/${entry.id}`, testId: 'things',
            rowTestId: (entry: Entry) => `thing-${entry.id}`, allHref, allLabel: 'Zu allen',
        },
        slots: {
            title: ({item}: {item: Entry}) => item.name,
            subline: ({item}: {item: Entry}) => `Nummer ${item.id}`,
            trailing: ({item}: {item: Entry}) => h('span', {'data-testid': `amount-${item.id}`}, `${item.id},00`),
        },
    })
}

/** One overview section: title, totals, a row per item with its link, subline and trailing part, and the whole list. */
describe('OverviewList', () => {
    it('shows each item as a link with its subline and trailing part', async () => {
        const view = await list('/station/finance/things')

        expect(view.get('[data-testid="things"]').text()).toContain('Offen')
        expect(view.get('[data-testid="things-sums"]').text()).toBe('Offen: 2')
        const row = view.get('[data-testid="thing-2"]')
        expect(row.get('a').attributes('href')).toBe('/station/finance/things/2')
        expect(row.get('a').text()).toBe('Zweiter')
        expect(row.text()).toContain('Nummer 2')
        expect(row.get('[data-testid="amount-2"]').text()).toBe('2,00')
        expect(view.get('[data-testid="things-all"]').attributes('href')).toBe('/station/finance/things')
    })

    it('leaves out the link to the whole list without a place for it', async () => {
        const view = await list()

        expect(view.find('[data-testid="things-all"]').exists()).toBe(false)
    })
})
