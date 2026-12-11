/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceReimbursement} from '@/api/generated/schema'
import {rejectReimbursement} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import {useDialogForm} from '@/composables/useDialogForm'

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

const {running, failure, run: reject} = useDialogForm(open, () => {
  reason.value = ''
}, async () => {
  if (!props.reimbursement) return false
  await rejectReimbursement(props.reimbursement.id, reason.value.trim())
}, () => props.onRejected())
</script>

<template>
  <FormDialog v-model="open" :ready="reimbursement !== null" :title="t('finance.reimbursements.rejectTitle')"
              :hint="t('finance.reimbursements.rejectHint')" danger :submit-icon="['fas', 'ban']"
              :submit-label="t('finance.reimbursements.reject')" :failure="failure" :running="running" :disabled="!reason.trim()"
              submit-testid="finance-reimbursement-reject-submit" @submit="reject">
    <LabelledField :label="t('finance.reimbursements.reason')">
      <TextAreaInput v-model="reason" :rows="3" data-testid="finance-reimbursement-reason"/>
    </LabelledField>
  </FormDialog>
</template>
