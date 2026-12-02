/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {describe, expect, it} from 'vitest'
import ReplacementAction from './ReplacementAction.vue'

interface Props {
    stage: 'PLANNED' | 'ORDERED' | null
    offered: boolean
    orderId?: number | null
    movementId?: number | null
}

function action(props: Props) {
    return mountSuspended(ReplacementAction, {props})
}

/** What a lost or damaged piece shows about its replacement. */
describe('ReplacementAction', () => {
    it('shows how far the order replacing a piece has come instead of offering another', async () => {
        expect((await action({stage: 'PLANNED', offered: true})).find('[data-testid="replacement-stage"]').text())
            .toBe('Ersatz geplant')
        const ordered = await action({stage: 'ORDERED', offered: true})
        expect(ordered.find('[data-testid="replacement-stage"]').text()).toBe('Ersatz bestellt')
        expect(ordered.find('[data-testid="replacement-procure"]').exists()).toBe(false)
    })

    it('leads to the order replacing a piece', async () => {
        const linked = await action({stage: 'PLANNED', offered: true, orderId: 12})
        expect(linked.find('[data-testid="replacement-order"]').attributes('href')).toBe('/station/inventory/procurement?entry=12')
    })

    it('offers an order only where one may be placed and no movement brings the replacement already', async () => {
        const offered = await action({stage: null, offered: true})
        await offered.find('[data-testid="replacement-procure"]').trigger('click')
        expect(offered.emitted('procure')).toHaveLength(1)

        expect((await action({stage: null, offered: false})).find('[data-testid="replacement-procure"]').exists()).toBe(false)
        const moving = await action({stage: null, offered: true, movementId: 5})
        expect(moving.find('[data-testid="replacement-procure"]').exists()).toBe(false)
        expect(moving.find('[data-testid="replacement-movement"]').attributes('href')).toBe('/station/inventory/movement/5')
    })
})
