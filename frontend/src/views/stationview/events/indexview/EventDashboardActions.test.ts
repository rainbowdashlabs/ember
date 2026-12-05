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

/** The station's dashboard starts a new event group; the association's, which has none, does not offer it. */
describe('EventDashboardActions', () => {
  beforeEach(() => {
    push.mockClear()
  })

  it('opens a new event group where the station has them', async () => {
    routes.current = {categories: 'event-categories', batch: 'event-batch', eventGroupCreate: 'event-group-new'}
    const wrapper = mount(EventDashboardActions)

    await wrapper.find('[data-testid="event-group-create"]').trigger('click')

    expect(push).toHaveBeenCalledWith({name: 'event-group-new'})
  })

  it('offers no event group where there are none', () => {
    routes.current = {categories: 'event-categories', batch: 'event-batch'}
    const wrapper = mount(EventDashboardActions)

    expect(wrapper.find('[data-testid="event-group-create"]').exists()).toBe(false)
  })

  it('opens the appointment wizard and, where the station has event groups, the event group wizard', async () => {
    routes.current = {createWizard: 'event-wizard', eventGroupWizard: 'event-group-wizard'}
    const wrapper = mount(EventDashboardActions)

    await wrapper.find('[data-testid="event-wizard-open"]').trigger('click')
    await wrapper.find('[data-testid="event-group-wizard-open"]').trigger('click')

    expect(push.mock.calls).toEqual([[{name: 'event-wizard'}], [{name: 'event-group-wizard'}]])
  })

  it('offers no event group wizard where there are no event groups', () => {
    routes.current = {createWizard: 'cluster-event-wizard'}
    const wrapper = mount(EventDashboardActions)

    expect(wrapper.find('[data-testid="event-wizard-open"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="event-group-wizard-open"]').exists()).toBe(false)
  })
})
