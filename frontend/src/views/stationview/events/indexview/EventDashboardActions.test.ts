/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import EventDashboardActions from './EventDashboardActions.vue'

const push = vi.hoisted(() => vi.fn())
vi.mock('vue-router', () => ({useRouter: () => ({push})}))
const routes = vi.hoisted(() => ({current: {} as Record<string, string>}))
vi.mock('@/composables/useEventRoutes', () => ({useEventRoutes: () => routes.current}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => true})}))

/**
 * The dashboard asks what to create and then how: an appointment and, at a station, an event group, each by form or
 * by wizard, and many appointments at once by form only. An association's dashboard offers no event group.
 */
describe('EventDashboardActions', () => {
  beforeEach(() => {
    push.mockClear()
  })

  async function choose(...testIds: string[]) {
    const wrapper = mount(EventDashboardActions, {global: {stubs: {Modal: {template: '<div><slot/></div>'}}}})
    await wrapper.get('[data-testid="events-create"]').trigger('click')
    for (const id of testIds) await wrapper.get(`[data-testid="${id}"]`).trigger('click')
    return wrapper
  }

  it('starts an event group by form or by wizard where the station has them', async () => {
    routes.current = {eventGroupCreate: 'event-group-new', eventGroupWizard: 'event-group-wizard'}

    await choose('create-option-event-group', 'create-way-manual')
    await choose('create-option-event-group', 'create-way-wizard')

    expect(push.mock.calls).toEqual([[{name: 'event-group-new'}], [{name: 'event-group-wizard'}]])
  })

  it('offers no event group where there are none', async () => {
    routes.current = {createWizard: 'cluster-event-wizard', batch: 'event-batch'}

    const wrapper = await choose()

    expect(wrapper.find('[data-testid="create-option-event-group"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="create-option-event"]').exists()).toBe(true)
  })

  it('opens the appointment form or the appointment wizard', async () => {
    routes.current = {createWizard: 'event-wizard'}

    const byForm = await choose('create-option-event', 'create-way-manual')
    await choose('create-option-event', 'create-way-wizard')

    expect(byForm.emitted('addEvent')).toHaveLength(1)
    expect(push.mock.calls).toEqual([[{name: 'event-wizard'}]])
  })

  it('starts many appointments at once without asking how, as there is no wizard for them', async () => {
    routes.current = {batch: 'event-batch'}

    const wrapper = await choose('create-option-batch')

    expect(push).toHaveBeenCalledWith({name: 'event-batch'})
    expect(wrapper.find('[data-testid="create-way-wizard"]').exists()).toBe(false)
  })
})
