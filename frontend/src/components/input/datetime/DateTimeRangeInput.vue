/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import {endFollower, wholeMoment} from './endFollower'
import DateTimeInput from './DateTimeInput.vue'

/**
 * A span entered as a start and an end, each a day and a time, side by side with half a row each. Both
 * values hold `yyyy-MM-ddTHH:mm` like a `datetime-local` field does.
 *
 * <p>Every form that asks for a span behaves the same through this: an empty end takes the start once a
 * whole start is entered, a changed start moves the end along so the span keeps its length, the end's
 * calendar starts at the start's day, and an end before the start is pointed out below both fields.
 *
 * <p>The end moves inside the start's own setter rather than by watching the value: the value belongs to
 * the caller, which also fills both when it reads a record, and a list handing a row another span would
 * otherwise move that one's end.
 */
const start = defineModel<string>('start', {required: true})
const end = defineModel<string>('end', {required: true})

const props = defineProps<{
  startLabel: string
  endLabel: string
  disabled?: boolean
  /** What the tests find the fields by: `{testId}-start`, `{testId}-end` and `{testId}-end-before-start`. */
  testId?: string
}>()

const testIdOf = (part: string) => `${props.testId ?? 'range'}-${part}`

const {t} = useI18n()
const id = useId()

let movedEnd: string | undefined
const follow = endFollower(() => end.value, moved => (movedEnd = moved))

const startInput = computed({
  get: () => start.value,
  set: value => {
    movedEnd = undefined
    follow(start.value, value)
    const filled = !end.value && wholeMoment(value) ? value : undefined
    start.value = value
    const nextEnd = movedEnd ?? filled
    if (nextEnd !== undefined) end.value = nextEnd
  },
})

const endsBeforeStart = computed(() => !!start.value && !!end.value && new Date(end.value) < new Date(start.value))
</script>

<template>
  <div class="space-y-1" data-date-range>
    <div class="grid gap-2 sm:grid-cols-2">
      <div class="space-y-1">
        <FieldLabel :for="`${id}-start`">{{ props.startLabel }}</FieldLabel>
        <DateTimeInput :id="`${id}-start`" v-model="startInput" :label="props.startLabel" :disabled="disabled"
                       :data-testid="testIdOf('start')"/>
      </div>
      <div class="space-y-1">
        <FieldLabel :for="`${id}-end`">{{ props.endLabel }}</FieldLabel>
        <DateTimeInput :id="`${id}-end`" v-model="end" :label="props.endLabel" :min="start" :disabled="disabled"
                       :data-testid="testIdOf('end')"/>
      </div>
    </div>
    <FieldHint v-if="endsBeforeStart" class="text-error" :data-testid="testIdOf('end-before-start')">
      {{ t('common.endBeforeStart') }}
    </FieldHint>
  </div>
</template>
