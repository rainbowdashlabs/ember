/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import AgentUsageSummary from './AgentUsageSummary.vue'
import {activeLocale} from '@/util/locale'

const agent = vi.hoisted(() => ({getUsage: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({agent}))

/** The agent's monthly usage is listed per month, and a station without runs reads as such. */
describe('AgentUsageSummary', () => {
    it('lists the months with their runs and tokens', async () => {
        agent.getUsage.mockResolvedValue([{month: '2026-12-01', runs: 3, inputTokens: 12000, outputTokens: 800}])
        const summary = mount(AgentUsageSummary)
        await flushPromises()

        const cells = summary.findAll('td').map(cell => cell.text())
        expect(cells[0]).toMatch(/2026$/)
        expect(cells.slice(1)).toEqual(['3', new Intl.NumberFormat(activeLocale()).format(12000), '800'])
    })

    it('shows a failed loading instead of claiming no runs', async () => {
        agent.getUsage.mockRejectedValue(new Error('offline'))
        const summary = mount(AgentUsageSummary)
        await flushPromises()

        expect(summary.text()).not.toContain('agent.usage.none')
    })

    it('reads an empty usage as no runs yet', async () => {
        agent.getUsage.mockResolvedValue([])
        const summary = mount(AgentUsageSummary)
        await flushPromises()

        expect(summary.text()).toContain('agent.usage.none')
    })
})
