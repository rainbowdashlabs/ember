/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useId} from 'vue'
import {useI18n} from 'vue-i18n'
import NumberInput from '@/components/input/number/NumberInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import HintIcon from '@/components/typography/HintIcon.vue'
import type {QueueOrder, RegistrationDeadline} from '@/api/generated/schema'
import RegistrationDeadlineInput from '../RegistrationDeadlineInput.vue'
import QueueOrderField from '../QueueOrderField.vue'

/**
 * Whether members sign up for an appointment, and on what terms: confirmation, deadline, until when members
 * withdraw themselves, places and the order of the waiting list once places are set. The appointment form and the creation wizard both mount
 * these fields.
 */
const requiresRegistration = defineModel<boolean>('requiresRegistration', {required: true})
const requiresConfirmation = defineModel<boolean>('requiresConfirmation', {required: true})
const registrationDeadline = defineModel<RegistrationDeadline>('registrationDeadline')
const withdrawalDeadline = defineModel<RegistrationDeadline>('withdrawalDeadline')
const registrationLimit = defineModel<number>('registrationLimit')
const queueOrder = defineModel<QueueOrder>('queueOrder')

defineProps<{
  /** Whether questions are asked, which are answered when signing up, so sign-up stays on. */
  signUpHeld?: boolean
  timeZone?: string | null
  /** The start of the next date, which the deadline preview is worked out from. */
  nextStart: string | null
  recurring: boolean
}>()

const {t} = useI18n()
const labelId = useId()
</script>

<template>
  <div class="flex items-center justify-between">
    <span class="flex items-center gap-1">
      <span :id="`${labelId}-registration`" class="text-sm font-medium">{{ t('events.requiresRegistration') }}</span>
      <HintIcon v-if="signUpHeld" :text="t('events.signUpHeldByQuestions')"/>
    </span>
    <ToggleInput v-model="requiresRegistration" :disabled="signUpHeld" :aria-labelledby="`${labelId}-registration`"
                 data-testid="event-requires-registration"/>
  </div>

  <template v-if="requiresRegistration">
    <div class="flex items-center justify-between">
      <span class="flex items-center gap-1">
        <span :id="`${labelId}-confirmation`" class="text-sm font-medium">{{ t('events.requiresConfirmation') }}</span>
        <HintIcon :text="t('events.requiresConfirmationHint')"/>
      </span>
      <ToggleInput v-model="requiresConfirmation" :aria-labelledby="`${labelId}-confirmation`"/>
    </div>

    <RegistrationDeadlineInput
        v-if="registrationDeadline"
        v-model="registrationDeadline"
        :time-zone="timeZone"
        :next-start="nextStart"
        :recurring="recurring"
    />

    <RegistrationDeadlineInput
        v-if="withdrawalDeadline"
        v-model="withdrawalDeadline"
        purpose="withdrawal"
        :time-zone="timeZone"
        :next-start="nextStart"
        :recurring="recurring"
    />

    <div class="space-y-1">
      <FieldLabel>{{ t('events.registrationLimit') }}</FieldLabel>
      <NumberInput v-model="registrationLimit" :placeholder="t('events.registrationLimitHint')" data-testid="event-registration-limit"/>
      <FieldHint>{{ t('registrationQueue.limitHint') }}</FieldHint>
    </div>

    <QueueOrderField v-if="queueOrder !== undefined && registrationLimit" v-model="queueOrder"/>
  </template>
</template>
