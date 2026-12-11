/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, computed } from 'vue'
import { useI18n } from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import {fromMember, userTypesOf} from '@/components/input/select/memberOption'
import {useConfirmAction} from '@/composables/useConfirmAction'
import MovementWizard from '@/views/stationview/inventory/movementwizard/MovementWizard.vue'
import type {WizardPrefill} from '@/views/stationview/inventory/movementwizard/useMovementWizard'
import {
  MovementPurpose,
  type FormerCheckReport,
  type MemberWithName,
  type MyInventoryItem,
} from '@/api/generated/schema'
import type {Failure} from '@/util/failure'
import FormerMemberDialog from '../former/FormerMemberDialog.vue'

const { t } = useI18n()

const props = defineProps<{
  memberDisplayName: string
  canMarkFormer: boolean
  formerCheck: FormerCheckReport | null
  formerCheckFailure: Failure | null
  markingFormer: boolean
  deletingMember: boolean
  allMembers: MemberWithName[]
  memberId: number
  memberDisplayNameFn: (m: MemberWithName) => string
}>()

const emit = defineEmits<{
  markFormer: []
  /** The dialog is about to open, so what keeps the member from leaving and what stays open is read again. */
  checkFormer: []
  deleteMember: []
  reassignItem: [itemId: number, targetMemberId: number]
  /** A movement was started for this member, so whatever is listed about them is out of date. */
  exchangeStarted: []
}>()

const {show: showFormerModal, target: formerTarget, request: requestMarkFormer, confirm: confirmMarkFormer} = useConfirmAction<true>({
  onConfirm: async () => { emit('markFormer') },
})

const showDeleteConfirm = ref(false)

const showReassignModal = ref(false)
const reassignItemRef = ref<MyInventoryItem | null>(null)
const reassignTargetId = ref('')

const showWizard = ref(false)
const wizardPrefill = ref<WizardPrefill>({})

const reassignTargets = computed(() =>
  props.allMembers.filter(m => m.id !== props.memberId).map(fromMember))

const reassignUserTypes = computed(() => userTypesOf(reassignTargets.value))

/**
 * Asks before marking the member former, which shift skips. A member who cannot be marked yet gets
 * the dialog either way, since it shows the reasons. The check is read again on every opening, since
 * a piece returned on this page changes it.
 *
 * <p>The dialog can open before the member's details have loaded, when nothing is known to stand in
 * the way yet. It holds its request from the start, so the confirm button it shows once they arrive
 * marks the member rather than doing nothing.
 */
function openFormerModal() {
  emit('checkFormer')
  if (props.canMarkFormer) {
    requestMarkFormer(true)
    return
  }
  formerTarget.value = true
  showFormerModal.value = true
}

/**
 * The first of the two questions before a member is deleted. Shift skips this one; the second is the
 * safety stop and always asks.
 */
const {show: showDeleteModal, request: requestDelete, confirm: confirmFirstStep} = useConfirmAction<true>({
  onConfirm: async () => {
    showDeleteConfirm.value = true
  },
})

function openDeleteModal() { requestDelete(true) }

function openReassignModal(item: MyInventoryItem) {
  reassignItemRef.value = item
  reassignTargetId.value = ''
  showReassignModal.value = true
}

function confirmReassign() {
  if (!reassignItemRef.value || !reassignTargetId.value) return
  emit('reassignItem', reassignItemRef.value.id, Number(reassignTargetId.value))
  showReassignModal.value = false
}

/**
 * A swap of this member's piece, raised the one way every swap is raised.
 *
 * <p>The piece answers the purpose, the member and the subject, so the wizard asks the reason and shows
 * the chain it would walk.
 */
function openExchangeModal(item: MyInventoryItem) {
  wizardPrefill.value = {
    purpose: MovementPurpose.EXCHANGE,
    memberId: props.memberId,
    itemId: item.id,
    inventoryId: item.inventoryId,
    oldSizeId: item.sizeId ?? null,
    skip: ['purpose', 'party', 'subject'],
  }
  showWizard.value = true
}

defineExpose({
  openFormerModal,
  openDeleteModal,
  openReassignModal,
  openExchangeModal,
})
</script>

<template>
  <FormerMemberDialog
      v-model="showFormerModal"
      :member-name="memberDisplayName"
      :report="formerCheck"
      :failure="formerCheckFailure"
      :marking="markingFormer"
      @confirm="confirmMarkFormer"
  />

  <ConfirmDeleteModal
      v-model="showDeleteModal"
      :title="t('memberDetail.deleteTitle')"
      :message="t('memberDetail.deleteText', { name: memberDisplayName })"
      :confirm-label="t('memberDetail.deleteConfirmAction')"
      @confirm="confirmFirstStep"
  >
    <MutedText tag="p">{{ t('memberDetail.deleteHint') }}</MutedText>
  </ConfirmDeleteModal>

  <Modal v-model="showDeleteConfirm" data-confirm-always>
    <div class="space-y-4">
      <SubHeader>{{ t('memberDetail.deleteConfirmTitle') }}</SubHeader>
      <p class="text-sm font-semibold text-error">{{ t('memberDetail.deleteConfirmText') }}</p>
      <ButtonRow pair align="end">
        <SecondaryButton @click="showDeleteConfirm = false">{{ t('common.cancel') }}</SecondaryButton>
        <ErrorButton :disabled="deletingMember" @click="emit('deleteMember'); showDeleteConfirm = false">
          {{ deletingMember ? t('common.loading') : t('memberDetail.deleteConfirmFinal') }}
        </ErrorButton>
      </ButtonRow>
    </div>
  </Modal>

  <Modal v-model="showReassignModal">
    <div class="space-y-4">
      <SubHeader>{{ t('memberDetail.reassignItem') }}</SubHeader>
      <p v-if="reassignItemRef" class="text-sm">
        {{ reassignItemRef.inventoryName }}, {{ reassignItemRef.name }}
        <SizeBadge>{{ reassignItemRef.sizeName ?? t('common.unisize') }}</SizeBadge>
      </p>
      <div class="space-y-1">
        <FieldLabel>{{ t('memberDetail.selectTargetMember') }}</FieldLabel>
        <MemberSelectInput
            v-model="reassignTargetId"
            :members="reassignTargets"
            :user-types="reassignUserTypes"
            :placeholder="t('memberDetail.selectTargetPlaceholder')"
        />
      </div>
      <ButtonRow pair align="end">
        <SecondaryButton @click="showReassignModal = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="!reassignTargetId" @click="confirmReassign">
          {{ t('memberDetail.reassignItem') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>

  <MovementWizard v-model="showWizard" :prefill="wizardPrefill" @started="emit('exchangeStarted')"/>
</template>
