/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import SuccessButton from '@/components/button/SuccessButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import InfoButton from '@/components/button/InfoButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import MemberName from '@/components/avatar/MemberName.vue'
import {useBreakpoint} from '@/composables/useBreakpoint'
import MemberCheckNotes from './MemberCheckNotes.vue'
import type {AttendanceStatus} from '@/api/attendance'
import type {MemberNotes} from '@/api/generated/schema'
import type {CheckRow} from './useCheckMode'
import type {PersonIdentity} from '@/util/personIdentity'

const {t} = useI18n()
const {isMobile} = useBreakpoint()

defineProps<{
  currentRow: CheckRow | null
  checkIndex: number
  totalUnchecked: number
  memberName: string
  memberIdentity?: PersonIdentity | null
  notes?: MemberNotes
  canManageSwap?: boolean
  canSignOffFound?: boolean
}>()

const emit = defineEmits<{
  setStatus: [status: AttendanceStatus]
  skip: []
  end: []
  moveSwap: [movementId: number, stepId: number, replacementItemId: number | null]
  dropSwap: [movementId: number]
  signOffFound: [itemId: number]
}>()

const statusButtons = ref<HTMLElement | null>(null)

/**
 * Brings the status buttons into view once the check opens. The panel opens above the member list, often far
 * from the button that started it, and on a phone nothing would seem to happen otherwise.
 */
watch(statusButtons, buttons => {
  buttons?.scrollIntoView?.({behavior: 'smooth', block: isMobile.value ? 'center' : 'nearest'})
})
</script>

<template>
  <NeutralContainer v-if="currentRow" class="space-y-4">
    <SectionHeader>{{ t('attendanceSession.checkMode') }}</SectionHeader>
    <div class="text-center space-y-4 py-4">
      <p class="text-2xl font-bold">
        <MemberName :identity="memberIdentity" size="md"/>
      </p>
      <p class="text-sm text-(--text-muted)">{{ checkIndex + 1 }} / {{ totalUnchecked }}</p>
      <MemberCheckNotes :notes="notes" part="birthday" class="text-left inline-block"/>
      <div ref="statusButtons" class="flex flex-col sm:flex-row justify-center gap-3 sm:gap-4" data-testid="check-status-buttons">
        <SuccessButton :icon="['fas', 'check']" :full-width="isMobile" @click="emit('setStatus', 'PRESENT')">
          {{ t('attendanceSession.present') }}
        </SuccessButton>
        <ErrorButton :icon="['fas', 'xmark']" :full-width="isMobile" @click="emit('setStatus', 'ABSENT')">
          {{ t('attendanceSession.absent') }}
        </ErrorButton>
        <InfoButton :icon="['fas', 'ban']" :full-width="isMobile" @click="emit('setStatus', 'DECLINED')">
          {{ t('attendanceSession.declined') }}
        </InfoButton>
      </div>
      <ButtonRow pair align="center" class="pt-2">
        <SecondaryButton @click="emit('skip')">{{ t('attendanceSession.skip') }}</SecondaryButton>
        <SecondaryButton @click="emit('end')">{{ t('attendanceSession.endCheck') }}</SecondaryButton>
      </ButtonRow>
      <MemberCheckNotes
          :notes="notes"
          :can-manage-swap="canManageSwap"
          :can-sign-off-found="canSignOffFound"
          part="actions"
          class="text-left inline-block"
          @move-swap="(movementId, stepId, replacementItemId) => emit('moveSwap', movementId, stepId, replacementItemId)"
          @drop-swap="(movementId) => emit('dropSwap', movementId)"
          @sign-off-found="(itemId) => emit('signOffFound', itemId)"
      />
    </div>
  </NeutralContainer>

  <div v-if="!currentRow" class="text-center py-6">
    <p class="text-lg font-semibold text-success">{{ t('attendanceSession.allChecked') }}</p>
    <SecondaryButton class="mt-3" @click="emit('end')">{{ t('attendanceSession.endCheck') }}</SecondaryButton>
  </div>
</template>
