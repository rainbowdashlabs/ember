/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts" generic="K extends string | number, U">
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import MutedText from '@/components/typography/MutedText.vue'
import RegistrationStatusBadge from '../RegistrationStatusBadge.vue'
import {isRefusal, type GivenAnswer} from '@/util/eventAnswers'
import {RegistrationStatus} from '@/api/generated/schema'

/**
 * What each person who has answered said, and the way to take it back.
 *
 * <p>One row per person rather than all of them across one wrapping line: somebody answering for
 * three children needs to see whose answer is whose.
 */
const props = defineProps<{
  rows: GivenAnswer<K, U>[]
  showNames: boolean
  /** Whether the appointment has to be signed up for, which decides what deleting a refusal means. */
  requiresRegistration: boolean
  /** Whether signing up is still taken, which a place given up offers to do again. */
  signUpOpen: boolean
  /** Whether the withdrawal deadline has passed, after which a confirmed place is given up only by the organisers. */
  withdrawalClosed?: boolean
  registering: boolean
  /** Whether the date is already over, which turns a wait on the waiting list into no place. */
  past?: boolean
}>()

const emit = defineEmits<{
  undo: [reference: U]
  update: [reference: U]
}>()

const {t} = useI18n()

/**
 * What taking one answer back is called, which follows the answer rather than the appointment.
 *
 * <p>Undoing is a deletion in both directions, never the opposite answer written down, so the word
 * has to show what disappears. A place given up is being signed off. A refusal taken back leaves no
 * answer at all, and what that means depends on the appointment: where everybody is expected it puts
 * the person back among them, and where a place has to be asked for it simply clears the refusal.
 * Reading this off the appointment alone once put "sign off" behind somebody who had already
 * refused. A place already given up is asked for anew, so its button signs up, and a wait on the
 * waiting list is left rather than signed off.
 */
function undoLabel(row: GivenAnswer<K, U>): string {
  if (row.placeGivenUp) return t('eventsUpcoming.register')
  const status: RegistrationStatus = row.status
  if (status === RegistrationStatus.QUEUED) return t('registrationQueue.leave')
  if (!isRefusal(status)) return t('eventsUpcoming.unregister')
  return props.requiresRegistration
      ? t('eventsUpcoming.undoDecline')
      : t('eventsUpcoming.register')
}

/** Whether a confirmed place is held by the passed withdrawal deadline, which only the organisers lift. */
function heldByDeadline(row: GivenAnswer<K, U>): boolean {
  return !!props.withdrawalClosed && row.status === RegistrationStatus.ACCEPTED && !row.placeGivenUp
}

/**
 * Whether a row offers anything to undo: a place given up only while signing up is still taken, and
 * a wait on the waiting list only while the date is still to come, and a confirmed place not once the
 * withdrawal deadline has passed.
 */
function canUndo(row: GivenAnswer<K, U>): boolean {
  if (row.status === RegistrationStatus.QUEUED && props.past) return false
  if (heldByDeadline(row)) return false
  return !row.placeGivenUp || props.signUpOpen
}
</script>

<template>
  <ButtonRow v-for="row in rows" :key="`reg-${row.key}`">
    <span v-if="showNames" class="min-w-28 truncate text-xs text-(--text-muted)">{{ row.name }}</span>
    <RegistrationStatusBadge :status="row.status" :queue-position="row.queuePosition" :past="past"/>

    <MutedText v-if="row.heldByField != null" size="sm" :data-testid="`held-by-field-${row.key}`">
      {{ row.heldByField ? t('eventsUpcoming.heldByNamedField', {field: row.heldByField})
        : t('eventsUpcoming.heldByField') }}
    </MutedText>
    <MutedText v-else-if="heldByDeadline(row)" size="sm" :data-testid="`withdrawal-closed-${row.key}`">
      {{ t('events.withdrawalRule.closed') }}
    </MutedText>
    <SecondaryButton
        v-else-if="canUndo(row)"
        :disabled="registering"
        :icon="['fas', 'rotate-left']"
        :data-testid="`undo-answer-${row.key}`"
        compact
        class="text-sm"
        @click.stop="emit('undo', row.undo)"
    >
      {{ undoLabel(row) }}
    </SecondaryButton>

    <PrimaryButton
        v-if="row.canUpdate"
        :disabled="registering"
        :icon="['fas', 'pen']"
        :data-testid="`update-answer-${row.key}`"
        compact
        class="text-sm"
        @click.stop="emit('update', row.undo)"
    >
      {{ t('eventDetail.updateAnswer') }}
    </PrimaryButton>

    <ErrorBadge v-if="row.answersMissing" :data-testid="`answer-missing-${row.key}`">
      {{ t('eventDetail.answerMissing') }}
    </ErrorBadge>

    <span v-if="row.createdByName" class="text-xs text-(--text-muted) italic">
      {{ t('common.createdBy', {name: row.createdByName}) }}
    </span>
  </ButtonRow>
</template>
