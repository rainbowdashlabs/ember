/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Alert from '@/components/feedback/Alert.vue'
import type {AttendanceStatus} from '@/api/attendance'
import type {AttendanceEntry, AttendanceSession, AttendanceTemplateField, MemberNotes, MemberWithName} from '@/api/generated/schema'
import type {PersonIdentity} from '@/util/personIdentity'
import type {CheckRow} from './useCheckMode'
import SessionToolbar from './SessionToolbar.vue'
import SessionHeader from './SessionHeader.vue'
import SessionTimeRulesPanel from './SessionTimeRulesPanel.vue'
import CheckModePanel from './CheckModePanel.vue'
import SessionFieldsPanel from './SessionFieldsPanel.vue'
import AttendanceSummary from './AttendanceSummary.vue'
import MemberListPanel from './MemberListPanel.vue'
import type {Failure} from '@/util/failure'
import type {MemberSection} from './memberSections'

const {t} = useI18n()

const selectedMemberId = defineModel<string>('selectedMemberId', {required: true})

defineProps<{
  loading: boolean
  /** What the last action or load ran into, described, or nothing where nothing has. */
  failure: Failure | null
  session: AttendanceSession | null
  canEdit: boolean
  locked: boolean
  canManage: boolean
  memberNotes: Map<number, MemberNotes>
  canManageSwap: boolean
  canSignOffFound: boolean
  checkMode: boolean
  checkIndex: number
  openRows: CheckRow[]
  currentCheckRow: CheckRow | null
  currentMemberName: string
  currentMemberIdentity: PersonIdentity | null
  templateFields: AttendanceTemplateField[]
  fieldValues: Map<number, string>
  groupMembers: Map<number, MemberWithName[]>
  allMembers: MemberWithName[]
  entries: AttendanceEntry[]
  memberSections: MemberSection[]
  /** When the appointment behind the sheet runs, absent where the sheet stands on its own. */
  eventStartTime: string | null
  eventEndTime: string | null
  /** Whether the sheet runs into another day, which is when a time needs its date beside it. */
  spansDays: boolean
}>()

const emit = defineEmits<{
  /** The sheet's preparation and follow-up rules were saved. */
  timeRulesChanged: []
  back: []
  export: []
  sync: []
  startCheckMode: []
  remove: []
  updateTitle: [value: string]
  updateStartTime: [value: string]
  updateEndTime: [value: string]
  updateCountedHours: [hours: number | null]
  updateBillAllCaregivers: [billAll: boolean]
  takeEventTimes: [startTime: string, endTime: string]
  checkSetStatus: [status: AttendanceStatus]
  skipCheck: []
  endCheckMode: []
  fieldUpdate: [fieldId: number, value: string, immediate: boolean]
  fieldMemberIds: [fieldId: number, memberIds: string[]]
  setStatus: [entryId: number, status: AttendanceStatus]
  enter: [memberId: number, status: AttendanceStatus]
  unlock: []
  lock: []
  openEvent: []
  moveSwap: [movementId: number, stepId: number, replacementItemId: number | null]
  dropSwap: [movementId: number]
  signOffFound: [itemId: number]
  checkIn: [entryId: number, time: string]
  checkOut: [entryId: number, time: string]
  resetTimes: [entryId: number]
  addMember: []
}>()
</script>

<template>
  <div class="space-y-6">
    <SessionToolbar
        :check-mode="checkMode"
        :unchecked-count="openRows.length"
        :readonly="!canEdit"
        :locked="locked"
        :can-manage="canManage"
        :event-id="session?.eventId ?? null"
        @unlock="emit('unlock')"
        @lock="emit('lock')"
        @open-event="emit('openEvent')"
        @back="emit('back')"
        @export="emit('export')"
        @sync="emit('sync')"
        @start-check-mode="emit('startCheckMode')"
        @remove="emit('remove')"
    />

    <Spinner v-if="loading" size="lg"/>
    <Alert v-if="locked" variant="info">
      {{ canManage ? t('attendanceSession.frozenForManager') : t('attendanceSession.frozen') }}
    </Alert>
    <FailureAlert :failure="failure"/>

    <template v-if="!loading && session">
      <SessionHeader
          :session="session"
          :readonly="!canEdit"
          :event-start-time="eventStartTime"
          :event-end-time="eventEndTime"
          @update-title="emit('updateTitle', $event)"
          @update-start-time="emit('updateStartTime', $event)"
          @update-end-time="emit('updateEndTime', $event)"
          @update-counted-hours="emit('updateCountedHours', $event)"
          @update-bill-all-caregivers="emit('updateBillAllCaregivers', $event)"
          @take-event-times="(start, end) => emit('takeEventTimes', start, end)"
      />

      <SessionTimeRulesPanel :session-id="session.id" :can-edit="canEdit" @changed="emit('timeRulesChanged')"/>

      <CheckModePanel
          v-if="checkMode"
          :current-row="currentCheckRow"
          :check-index="checkIndex"
          :total-unchecked="openRows.length"
          :member-name="currentMemberName"
          :member-identity="currentMemberIdentity"
          :notes="currentCheckRow ? memberNotes.get(currentCheckRow.memberId) : undefined"
          :can-manage-swap="canManageSwap"
          :can-sign-off-found="canSignOffFound"
          @set-status="emit('checkSetStatus', $event)"
          @skip="emit('skipCheck')"
          @end="emit('endCheckMode')"
          @move-swap="(movementId, stepId, replacementItemId) => emit('moveSwap', movementId, stepId, replacementItemId)"
          @drop-swap="(movementId) => emit('dropSwap', movementId)"
          @sign-off-found="(itemId) => emit('signOffFound', itemId)"
      />

      <template v-if="!checkMode">
        <SessionFieldsPanel
            :template-fields="templateFields"
            :field-values="fieldValues"
            :group-members="groupMembers"
            :all-members="allMembers"
            :readonly="!canEdit"
            @field-update="(fieldId, value, immediate) => emit('fieldUpdate', fieldId, value, immediate)"
            @field-member-ids="(fieldId, memberIds) => emit('fieldMemberIds', fieldId, memberIds)"
        />

        <AttendanceSummary :entries="entries" :member-sections="memberSections"/>

        <MemberListPanel
            v-model:selected-member-id="selectedMemberId"
            :entries="entries"
            :all-members="allMembers"
            :member-sections="memberSections"
            :readonly="!canEdit"
            :session-end="session.endTime"
            :session-start="session.startTime"
            :spans-days="spansDays"
            :member-notes="memberNotes"
            :can-manage-swap="canManageSwap"
            :can-sign-off-found="canSignOffFound"
            @set-status="(entryId, status) => emit('setStatus', entryId, status)"
            @enter="(memberId, status) => emit('enter', memberId, status)"
            @move-swap="(movementId, stepId, replacementItemId) => emit('moveSwap', movementId, stepId, replacementItemId)"
            @drop-swap="(movementId) => emit('dropSwap', movementId)"
            @sign-off-found="(itemId) => emit('signOffFound', itemId)"
            @check-in="(entryId, time) => emit('checkIn', entryId, time)"
            @check-out="(entryId, time) => emit('checkOut', entryId, time)"
            @reset-times="emit('resetTimes', $event)"
            @add-member="emit('addMember')"
        />
      </template>
    </template>
  </div>
</template>
