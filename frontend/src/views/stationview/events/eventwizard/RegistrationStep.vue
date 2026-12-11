/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {isRecurringEvent} from '@/api/events'
import type {EventEditor} from '../eventeditview/useEventEditor'
import EventSignUpFields from '../eventshared/form/EventSignUpFields.vue'
import EventTurnoutFields from '../eventshared/form/EventTurnoutFields.vue'
import {nextStartOf} from '../eventshared/form/nextStart'

/**
 * Whether members sign up and on what terms, with the appointment form's own fields; the minimum is asked
 * only once sign-up is on.
 */
const props = defineProps<{
  editor: EventEditor
  /** Whether the template's questions keep sign-up on. */
  signUpHeld: boolean
  timeZone: string | null
}>()

const state = props.editor.form.state
const recurring = computed(() => isRecurringEvent(state.eventType))
const nextStart = computed(() => nextStartOf(state.startTime, state.eventType, state.dayOfWeek, props.timeZone))
</script>

<template>
  <div class="space-y-4">
    <EventSignUpFields
        v-model:queue-order="state.queueOrder"
        v-model:registration-deadline="state.registrationDeadline"
        v-model:withdrawal-deadline="state.withdrawalDeadline"
        v-model:registration-limit="state.registrationLimit"
        v-model:requires-confirmation="state.requiresConfirmation"
        v-model:requires-registration="state.requiresRegistration"
        :next-start="nextStart"
        :recurring="recurring"
        :sign-up-held="signUpHeld"
        :time-zone="timeZone"
    />
    <EventTurnoutFields
        v-if="state.requiresRegistration"
        v-model:min-registrations="state.minRegistrations"
        v-model:threshold-days="state.thresholdDays"
    />
  </div>
</template>
