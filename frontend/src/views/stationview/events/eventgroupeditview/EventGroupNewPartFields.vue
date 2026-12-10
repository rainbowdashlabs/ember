/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import DateTimeInput from '@/components/input/datetime/DateTimeInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import {endFollower, wholeMoment} from '@/composables/useEndFollowsStart'
import type {NewPart} from './newPart'

/**
 * An appointment written for an event group: its name, start and end, the end following the start, and the
 * set it goes into. An empty end takes the start once a whole start is entered, as in the appointment form.
 * The parts editor and the creation wizard both mount these fields. Start and end take
 * half a row each, as in the appointment form, since a third of a row cuts off the day and the time.
 */
const part = defineModel<NewPart>({required: true})
const set = defineModel<number>('set', {required: true})

defineProps<{
  /** The sets to choose from, each by the value the caller keeps it under. */
  sets: {value: number, name: string}[]
}>()

const {t} = useI18n()
const id = useId()

/**
 * The end moves with the start inside the start's own setter rather than by watching the value: the value
 * belongs to the caller, and a list handing a row another appointment would otherwise move that one's end.
 */
let movedEnd: string | undefined
const follow = endFollower(() => part.value.end, moved => (movedEnd = moved))
const start = computed({
  get: () => part.value.start,
  set: value => {
    movedEnd = undefined
    follow(part.value.start, value)
    const filled = !part.value.end && wholeMoment(value) ? value : undefined
    part.value = {...part.value, start: value, end: movedEnd ?? filled ?? part.value.end}
  },
})
const end = computed({get: () => part.value.end, set: value => (part.value = {...part.value, end: value})})
</script>

<template>
  <div class="space-y-2">
    <FieldLabel :for="`${id}-name`">{{ t('eventGroups.partName') }}</FieldLabel>
    <TextInput :id="`${id}-name`" :model-value="part.name" data-testid="event-group-part-name"
               @update:model-value="value => (part = {...part, name: value ?? ''})"/>
    <div class="grid gap-2 sm:grid-cols-2">
      <div>
        <FieldLabel :for="`${id}-start`">{{ t('eventGroups.partStart') }}</FieldLabel>
        <DateTimeInput :id="`${id}-start`" v-model="start"/>
      </div>
      <div>
        <FieldLabel :for="`${id}-end`">{{ t('eventGroups.partEnd') }}</FieldLabel>
        <DateTimeInput :id="`${id}-end`" v-model="end" :min="start"/>
      </div>
      <div>
        <FieldLabel :for="`${id}-set`">{{ t('eventGroups.partSet') }}</FieldLabel>
        <SelectInput :id="`${id}-set`" v-model="set" data-testid="event-group-part-set">
          <option v-for="option in sets" :key="option.value" :value="option.value">{{ option.name }}</option>
        </SelectInput>
      </div>
    </div>
  </div>
</template>
