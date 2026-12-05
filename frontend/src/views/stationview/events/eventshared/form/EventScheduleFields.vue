/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import DateTimeInput from '@/components/input/datetime/DateTimeInput.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import {needsDayOfWeek} from '@/api/events'
import {EventType} from '@/api/generated/schema'
import {weekdayName} from '@/util/format'
import RepeatEndField from '../RepeatEndField.vue'
import {endsBeforeStart} from '../../eventeditview/eventFormState'

/**
 * When an appointment takes place: start and end, and whether and how it repeats. The appointment form
 * and the creation wizard both mount these fields.
 *
 * <p>An appointment may run past midnight and over several days, so only the one order that cannot
 * happen is called out: an end before the start. It reaches further than the appointment itself, since
 * an attendance sheet takes its times from here.
 */
const eventType = defineModel<string>('eventType', {required: true})
const dayOfWeek = defineModel<string>('dayOfWeek')
const startTime = defineModel<string>('startTime', {required: true})
const endTime = defineModel<string>('endTime', {required: true})
const repeatUntil = defineModel<string>('repeatUntil')
const repeatCount = defineModel<number>('repeatCount')

defineProps<{
  /** Whether the appointment is part of an event group, which keeps it a one-time appointment. */
  eventGroupPart?: boolean
}>()

const {t} = useI18n()

const endsBeforeItStarts = computed(() => endsBeforeStart(startTime.value, endTime.value))

/** Whether the appointment repeats, in any rhythm. */
const recurring = computed(() => eventType.value !== EventType.ONE_TIME)

/** Switches between a single appointment and a weekly series, the rhythm a series starts with. */
function setRecurring(repeats: boolean) {
  eventType.value = repeats ? EventType.RECURRING : EventType.ONE_TIME
}
</script>

<template>
  <div class="space-y-1">
    <div class="grid grid-cols-1 items-center gap-2 sm:grid-cols-[minmax(0,1fr)_auto_minmax(0,1fr)] sm:gap-3">
      <DateTimeInput v-model="startTime" :label="t('events.startTime')" data-testid="event-start"/>
      <span class="text-sm text-(--text-muted)">{{ t('events.until') }}</span>
      <DateTimeInput v-model="endTime" :label="t('events.endTime')" :min="startTime" data-testid="event-end"/>
    </div>
    <FieldHint v-if="endsBeforeItStarts" data-testid="event-end-before-start" class="text-error">
      {{ t('events.endBeforeStart') }}
    </FieldHint>
  </div>

  <div v-if="!eventGroupPart" class="flex flex-wrap items-center gap-3">
    <label class="flex items-center gap-2 text-sm font-medium" data-testid="event-type-toggle">
      <ToggleInput :model-value="recurring" @update:model-value="setRecurring"/>
      {{ t('events.typeRecurringShort') }}
    </label>
    <SelectInput v-if="recurring" v-model="eventType" :aria-label="t('events.type')">
      <option :value="EventType.RECURRING">{{ t('events.typeRecurring') }}</option>
      <option :value="EventType.MONTHLY_FIRST">{{ t('events.typeMonthlyFirst') }}</option>
      <option :value="EventType.QUARTERLY">{{ t('events.typeQuarterly') }}</option>
      <option :value="EventType.YEARLY">{{ t('events.typeYearly') }}</option>
    </SelectInput>
    <SelectInput v-if="needsDayOfWeek(eventType)" v-model="dayOfWeek" :aria-label="t('events.dayOfWeek')">
      <option v-for="day in 7" :key="day" :value="String(day)">{{ weekdayName(day) }}</option>
    </SelectInput>
  </div>

  <RepeatEndField
      v-if="recurring && repeatUntil !== undefined"
      v-model:until="repeatUntil"
      v-model:count="repeatCount"
  />
</template>
