/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import EventGroupNewPartFields from './EventGroupNewPartFields.vue'
import type {NewPart} from './newPart'

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

/** Mounts the fields on a part and returns the parts they handed back, newest last. */
function mountFields(part: NewPart) {
  const wrapper = mount(EventGroupNewPartFields, {
    props: {modelValue: part, set: 0, sets: [{value: 0, name: 'Übung'}]},
    global: {plugins: [i18n]},
  })
  const emitted = () => (wrapper.emitted('update:modelValue') ?? []).map(args => args[0] as NewPart)
  return {wrapper, emitted}
}

/** Types a start of 10 April 2027, 10:00 into the first date and time fields. */
async function enterStart(wrapper: ReturnType<typeof mountFields>['wrapper']) {
  await wrapper.find('[data-testid="event-group-part-start"] input[type="date"]').setValue('2027-04-10')
  await wrapper.find('[data-testid="event-group-part-start"] input[type="time"]').setValue('10:00')
}

describe('EventGroupNewPartFields', () => {
  it('gives an empty end the start once a whole start is entered', async () => {
    const {wrapper, emitted} = mountFields({name: 'Tag 1', start: '', end: ''})

    await enterStart(wrapper)

    expect(emitted().at(-1)).toMatchObject({start: '2027-04-10T10:00', end: '2027-04-10T10:00'})
  })

  it('leaves an end alone that is already set when the start is entered first', async () => {
    const {wrapper, emitted} = mountFields({name: 'Tag 1', start: '', end: '2027-04-10T18:00'})

    await enterStart(wrapper)

    expect(emitted().at(-1)?.end).toBe('2027-04-10T18:00')
  })
})
