/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {RentalAvailability, RentalLineRequest} from '@/api/publicRental'
import {shiftIsoDate} from '@/util/format'
import {daysBetween, type ListLine} from './listAvailability'
import ListAvailabilityCalendar from './ListAvailabilityCalendar.vue'

enableAutoUnmount(afterEach)

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {
    lendingCalendar: {
        enough: 'reicht', upTo: 'nur bis zu {count}', misfitHint: 'passt nicht am {day}', dayLabel: '{day}: {state}',
        checking: 'wird geprüft', noFreeWindow: 'kein Zeitraum', listState: {free: 'alles frei', unknown: 'nicht bekannt'},
    },
}, en: {}}, missingWarn: false, fallbackWarn: false})

const BENCHES: ListLine = {target: 'art-3', quantity: 20, name: 'Bänke'}

/** Twenty benches are free every day but the 12th of June 2030, which has twelve; the 20th is closed. */
function answer(from: string, to: string, lines: RentalLineRequest[]): RentalAvailability {
    const days: RentalAvailability['days'] = []
    for (let day = from; day <= to; day = shiftIsoDate(day, 1)) {
        const free = day === '2030-06-12' ? 12 : 40
        days.push({day, closed: day === '2030-06-20', lines: lines.map(line => {
            const upTo = Math.min(free, line.quantity)
            return {target: line.target, fits: free >= line.quantity, upTo}
        })})
    }
    return {days}
}

const fetchAvailability = vi.fn(async (from: string, to: string, lines: RentalLineRequest[]) => answer(from, to, lines))

async function calendar(dateFrom = '2030-06-10', dateTo = '', lines: ListLine[] = [BENCHES]) {
    const wrapper = mount(ListAvailabilityCalendar, {
        props: {
            lines, fetchAvailability, dateFrom, dateTo,
            onPick: (from: string, to: string) => wrapper.setProps({dateFrom: from, dateTo: to}),
        },
        global: {plugins: [i18n], stubs: {IconButton: false}},
    })
    await flushPromises()
    return wrapper
}

/** Lets the pause after a changed number pass, and every answer arrive. */
async function afterTyping() {
    await new Promise(resolve => setTimeout(resolve, 350))
    await flushPromises()
}

function dayCell(wrapper: Awaited<ReturnType<typeof calendar>>, date: string) {
    return wrapper.get(`[data-day="${date}"]`)
}

/** The calendar of a guest's list shows when everything in it is free and picks only windows where it all fits. */
describe('ListAvailabilityCalendar', () => {
    beforeEach(() => {
        fetchAvailability.mockReset().mockImplementation(async (from, to, lines) => answer(from, to, lines))
    })

    it('asks for the shown month with the list and colours the days for its numbers', async () => {
        const wrapper = await calendar()

        expect(fetchAvailability).toHaveBeenCalledWith('2030-06-01', '2030-06-30', [{target: 'art-3', quantity: 20}])
        expect(dayCell(wrapper, '2030-06-11').classes()).toContain('bg-success/25')
        expect(dayCell(wrapper, '2030-06-12').classes()).toContain('bg-bg-light-accent')
        expect(dayCell(wrapper, '2030-06-20').classes()).toContain('blocked-hatch')
        expect(dayCell(wrapper, '2030-06-10').classes()).toContain('ring-2')
    })

    it('recolours a smaller number at once without asking again, and asks again for a larger one', async () => {
        const wrapper = await calendar()

        await wrapper.setProps({lines: [{...BENCHES, quantity: 12}]})
        await flushPromises()
        expect(fetchAvailability).toHaveBeenCalledTimes(1)
        expect(dayCell(wrapper, '2030-06-12').classes()).toContain('bg-success/25')

        await wrapper.setProps({lines: [{...BENCHES, quantity: 30}]})
        await afterTyping()
        expect(fetchAvailability).toHaveBeenCalledTimes(2)
        expect(fetchAvailability).toHaveBeenLastCalledWith('2030-06-01', '2030-06-30', [{target: 'art-3', quantity: 30}])
    })

    it('takes a window where everything fits, and marks the first day that does not otherwise', async () => {
        const wrapper = await calendar()

        await dayCell(wrapper, '2030-06-14').trigger('click')
        await flushPromises()
        expect(wrapper.find('[data-testid="lending-list-misfit"]').text()).toContain('12.06.2030')
        expect(dayCell(wrapper, '2030-06-12').classes()).toContain('ring-error')
        expect(wrapper.emitted('pick')).toBeUndefined()

        await dayCell(wrapper, '2030-06-11').trigger('click')
        await flushPromises()
        await dayCell(wrapper, '2030-06-13').trigger('click')
        await dayCell(wrapper, '2030-06-15').trigger('click')
        await flushPromises()
        expect(wrapper.emitted('pick')).toEqual([['2030-06-10', '2030-06-11'], ['2030-06-13', ''], ['2030-06-13', '2030-06-15']])
        expect(wrapper.find('[data-testid="lending-list-misfit"]').exists()).toBe(false)
    })

    it('shows for the day clicked how far each line reaches', async () => {
        const wrapper = await calendar('2030-06-01', '2030-06-01')

        await dayCell(wrapper, '2030-06-12').trigger('click')
        await flushPromises()
        expect(wrapper.get('[data-testid="lending-list-day-line"]').text()).toContain('nur bis zu 12')

        await dayCell(wrapper, '2030-06-13').trigger('click')
        await flushPromises()
        expect(wrapper.get('[data-testid="lending-list-day-line"]').text()).toContain('reicht')
    })

    it('jumps to the nearest window of the same length where everything fits', async () => {
        const wrapper = await calendar('2030-06-10', '2030-06-11')

        await wrapper.get('[data-testid="lending-list-next-free"]').trigger('click')
        await flushPromises()
        expect(wrapper.emitted('pick')?.at(-1)).toEqual(['2030-06-13', '2030-06-14'])
    })

    it('asks nothing for an empty list', async () => {
        await calendar('2030-06-10', '', [])

        expect(fetchAvailability).not.toHaveBeenCalled()
    })

    it('asks once after a run of changed numbers, and drops an older answer arriving after a newer one', async () => {
        const wrapper = await calendar()
        const pending: (() => void)[] = []
        fetchAvailability.mockImplementation((from, to, lines) =>
            new Promise(resolve => pending.push(() => resolve(answer(from, to, lines)))))

        await wrapper.setProps({lines: [{...BENCHES, quantity: 25}]})
        await wrapper.setProps({lines: [{...BENCHES, quantity: 30}]})
        await afterTyping()
        expect(fetchAvailability).toHaveBeenCalledTimes(2)

        await wrapper.setProps({lines: [{...BENCHES, quantity: 35}]})
        await afterTyping()
        expect(fetchAvailability).toHaveBeenCalledTimes(3)
        pending[1]!()
        await flushPromises()
        pending[0]!()
        await flushPromises()

        expect(dayCell(wrapper, '2030-06-11').classes()).toContain('bg-success/25')
        expect(dayCell(wrapper, '2030-06-11').attributes('aria-label')).toContain('alles frei')
    })

    it('checks the chosen window again when a number changes', async () => {
        const wrapper = await calendar('2030-06-11', '2030-06-13', [{...BENCHES, quantity: 10}])
        expect(wrapper.find('[data-testid="lending-list-misfit"]').exists()).toBe(false)

        await wrapper.setProps({lines: [BENCHES]})
        await afterTyping()
        expect(wrapper.get('[data-testid="lending-list-misfit"]').text()).toContain('12.06.2030')
    })

    it('forgets what it knew when the list is asked elsewhere', async () => {
        const wrapper = await calendar()
        const elsewhere = vi.fn(async (from: string, to: string, lines: RentalLineRequest[]) => answer(from, to, lines))

        await wrapper.setProps({fetchAvailability: elsewhere})
        await flushPromises()
        expect(elsewhere).toHaveBeenCalledWith('2030-06-01', '2030-06-30', [{target: 'art-3', quantity: 20}])
    })

    it('asks at most the longest span at a time while searching, and shows when nothing fits', async () => {
        fetchAvailability.mockImplementation(async (from, to, lines) => {
            const full = answer(from, to, lines)
            return {days: full.days.map(day => ({...day, lines: day.lines.map(line => ({...line, fits: false, upTo: 0}))}))}
        })
        const wrapper = await calendar('2030-06-10', '2030-06-11')

        await wrapper.get('[data-testid="lending-list-next-free"]').trigger('click')
        await flushPromises()
        for (const [from, to] of fetchAvailability.mock.calls) expect(daysBetween(from, to).length).toBeLessThanOrEqual(62)
        expect(wrapper.get('[data-testid="lending-list-nothing-free"]').text()).toBe('kein Zeitraum')
        expect(wrapper.emitted('pick')).toBeUndefined()
    })

    it('shows a failed call and marks the days not known rather than being checked', async () => {
        fetchAvailability.mockRejectedValue(new Error('offline'))
        const wrapper = await calendar()

        expect(wrapper.findComponent(FailureAlert).props('failure')).not.toBeNull()
        expect(dayCell(wrapper, '2030-06-11').attributes('aria-label')).toContain('nicht bekannt')
    })

    it('asks again with the changed list when it changes while a tap waits for its answer', async () => {
        const wrapper = await calendar('2030-06-01', '2030-06-01', [{...BENCHES, quantity: 10}])
        let release!: () => void
        fetchAvailability.mockImplementationOnce((from, to, lines) =>
            new Promise(resolve => { release = () => resolve(answer(from, to, lines)) }))

        await wrapper.setProps({lines: [BENCHES]})
        await dayCell(wrapper, '2030-06-14').trigger('click')
        await wrapper.setProps({lines: [{...BENCHES, quantity: 25}]})
        release()
        await flushPromises()

        expect(fetchAvailability).toHaveBeenCalledWith('2030-06-14', '2030-06-14', [{target: 'art-3', quantity: 25}])
        expect(wrapper.emitted('pick')?.at(-1)).toEqual(['2030-06-14', ''])
    })
})
