/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useId, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import DateTimeRangeInput from '@/components/input/datetime/DateTimeRangeInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import type {NewPart} from './newPart'

/**
 * An appointment written for an event group: its name, start and end, the end following the start, and the
 * set it goes into. The parts editor and the creation wizard both mount these fields.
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
 * The part with every change of this tick in it. A new start can move the end in the same tick, and the
 * value belongs to the caller, so the second change would otherwise be built on the part from before the
 * first and undo it.
 */
let latest = part.value
watch(part, value => (latest = value), {flush: 'sync'})

function patch(change: Partial<NewPart>) {
  latest = {...latest, ...change}
  part.value = latest
}
</script>

<template>
  <div class="space-y-2">
    <FieldLabel :for="`${id}-name`">{{ t('eventGroups.partName') }}</FieldLabel>
    <TextInput :id="`${id}-name`" :model-value="part.name" data-testid="event-group-part-name"
               @update:model-value="value => patch({name: value ?? ''})"/>
    <DateTimeRangeInput :start="part.start" :end="part.end"
                        :start-label="t('eventGroups.partStart')" :end-label="t('eventGroups.partEnd')"
                        test-id="event-group-part"
                        @update:start="start => patch({start})"
                        @update:end="end => patch({end})"/>
    <div class="grid gap-2 sm:grid-cols-2">
      <div>
        <FieldLabel :for="`${id}-set`">{{ t('eventGroups.partSet') }}</FieldLabel>
        <SelectInput :id="`${id}-set`" v-model="set" data-testid="event-group-part-set">
          <option v-for="option in sets" :key="option.value" :value="option.value">{{ option.name }}</option>
        </SelectInput>
      </div>
    </div>
  </div>
</template>
