/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {reopenYear} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * Opens a closed financial year again, for whoever sets up the finances. A reason is needed, and the reopening
 * stays on the year's record with it.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  accountId: number
  year: number
  onReopened: () => Promise<void> | void
}>()

const {t} = useI18n()
const reason = ref('')

const {running: saving, failure, run: submit, clearError} = useAsyncAction(async () => {
  await reopenYear(props.accountId, props.year, reason.value.trim())
  open.value = false
  await props.onReopened()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  reason.value = ''
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md" data-confirm-always>
    <div class="space-y-4">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.yearClose.reopenTitle', {year}) }}</SubHeader>
        <HintIcon :text="t('finance.yearClose.reopenHint')"/>
      </div>
      <LabelledField :label="t('finance.yearClose.reason')">
        <TextAreaInput v-model="reason" :rows="3" maxlength="1000" data-testid="finance-year-reason"/>
      </LabelledField>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="saving || reason.trim() === ''" :icon="['fas', 'lock-open']" data-testid="finance-year-reopen-submit" @click="submit">
          {{ t('finance.yearClose.reopen') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
