/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceReimbursement} from '@/api/generated/schema'
import {rejectReimbursement} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * Turns down a reimbursement with a reason the member reads. Its receipt is let go, since nothing was booked
 * on it.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  reimbursement: FinanceReimbursement | null
  onRejected: () => Promise<void> | void
}>()

const {t} = useI18n()
const reason = ref('')

const {running, failure, run: reject, clearError} = useAsyncAction(async () => {
  if (!props.reimbursement) return
  await rejectReimbursement(props.reimbursement.id, reason.value.trim())
  open.value = false
  await props.onRejected()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  reason.value = ''
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md" data-confirm-always>
    <div v-if="reimbursement" class="space-y-4">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.reimbursements.rejectTitle') }}</SubHeader>
        <HintIcon :text="t('finance.reimbursements.rejectHint')"/>
      </div>
      <LabelledField :label="t('finance.reimbursements.reason')">
        <TextAreaInput v-model="reason" :rows="3" data-testid="finance-reimbursement-reason"/>
      </LabelledField>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <ErrorButton :icon="['fas', 'ban']" :disabled="running || !reason.trim()" data-testid="finance-reimbursement-reject-submit"
                     @click="reject">
          {{ t('finance.reimbursements.reject') }}
        </ErrorButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
