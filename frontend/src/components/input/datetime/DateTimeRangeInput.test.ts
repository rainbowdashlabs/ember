/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import DateTimeRangeInput from './DateTimeRangeInput.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

/** Mounts the range on a start and an end that follow what it hands back, the way a `v-model` does. */
function mountRange(start: string, end: string) {
  const wrapper = mount(DateTimeRangeInput, {
    props: {
      start,
      end,
      startLabel: 'Beginn',
      endLabel: 'Ende',
      'onUpdate:start': (value: string) => wrapper.setProps({start: value}),
      'onUpdate:end': (value: string) => wrapper.setProps({end: value}),
    },
    global: {plugins: [i18n]},
  })
  return wrapper
}

/** Types a day and a time into the start's two halves. */
async function enterStart(wrapper: ReturnType<typeof mountRange>, day: string, time: string) {
  await wrapper.find('[data-testid="range-start"] input[type="date"]').setValue(day)
  await wrapper.find('[data-testid="range-start"] input[type="time"]').setValue(time)
}

describe('DateTimeRangeInput', () => {
  it('gives an empty end the start once a whole start is entered', async () => {
    const wrapper = mountRange('', '')

    await enterStart(wrapper, '2027-04-10', '10:00')

    expect(wrapper.props('end')).toBe('2027-04-10T10:00')
  })

  it('moves the end along when only the start is changed', async () => {
    const wrapper = mountRange('2027-04-10T10:00', '2027-04-10T12:30')

    await wrapper.find('[data-testid="range-start"] input[type="date"]').setValue('2027-04-17')

    expect(wrapper.props('start')).toBe('2027-04-17T10:00')
    expect(wrapper.props('end')).toBe('2027-04-17T12:30')
  })

  it('points out an end before the start', () => {
    expect(mountRange('2027-04-10T10:00', '2027-04-10T09:00').find('[data-testid="range-end-before-start"]').exists()).toBe(true)
    expect(mountRange('2027-04-10T10:00', '2027-04-10T11:00').find('[data-testid="range-end-before-start"]').exists()).toBe(false)
  })
})
