/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {useEventGroupSettings} from './useEventGroupSettings'

const api = vi.hoisted(() => ({
  eventGroups: {getSettings: vi.fn(), setSettings: vi.fn()},
  attendance: {listTemplateFields: vi.fn()},
}))
vi.mock('@/api', () => api)

describe('useEventGroupSettings', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    api.eventGroups.getSettings.mockResolvedValue({
      templateId: 4, categoryId: 2, reminderDays: [3],
      fieldDefaults: [{eventId: 7, fieldId: 11, source: 'VALUE', value: 'Herr Krause'}],
    })
    api.attendance.listTemplateFields.mockResolvedValue([{id: 11, name: 'Ausbilder'}])
  })

  it('holds the fields of the chosen sheet and none without one', async () => {
    const settings = useEventGroupSettings()
    await settings.load(7)
    await flushPromises()

    expect(api.attendance.listTemplateFields).toHaveBeenCalledWith(4)
    expect(settings.templateFields.value.map(field => field.id)).toEqual([11])

    settings.setTemplate('')
    await flushPromises()

    expect(settings.templateFields.value).toEqual([])
  })

  it('sends back what it read, pre-fills included', async () => {
    const settings = useEventGroupSettings()
    await settings.load(7)

    expect(settings.request()).toEqual({
      templateId: 4, categoryId: 2, reminderDays: [3],
      fieldDefaults: [{fieldId: 11, source: 'VALUE', value: 'Herr Krause'}],
    })
  })

  it('sends no pre-fills once the template is cleared', async () => {
    const settings = useEventGroupSettings()
    await settings.load(7)
    settings.setTemplate('')
    settings.setCategory('')
    settings.setReminders([])

    expect(settings.request()).toEqual({templateId: null, categoryId: null, reminderDays: [], fieldDefaults: []})
  })

  it('offers no pre-fill for a sheet field one of the event group\'s fields fills in and sends none for it', async () => {
    api.attendance.listTemplateFields.mockResolvedValue([{id: 11, name: 'Ausbilder'}, {id: 12, name: 'Thema'}])
    const answered: number[] = []
    const settings = useEventGroupSettings(() => answered)
    await settings.load(7)
    await flushPromises()

    expect(settings.prefillableFields.value.map(field => field.id)).toEqual([11, 12])

    answered.push(11)

    expect(settings.request().fieldDefaults).toEqual([])
  })
})
