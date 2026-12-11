/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {reopenYear} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import {useDialogForm} from '@/composables/useDialogForm'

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

const {running: saving, failure, run: submit} = useDialogForm(open, () => {
  reason.value = ''
}, () => reopenYear(props.accountId, props.year, reason.value.trim()), () => props.onReopened())
</script>

<template>
  <FormDialog v-model="open" :title="t('finance.yearClose.reopenTitle', {year})" :hint="t('finance.yearClose.reopenHint')"
              :submit-icon="['fas', 'lock-open']" :submit-label="t('finance.yearClose.reopen')" :failure="failure" :running="saving"
              :disabled="reason.trim() === ''" submit-testid="finance-year-reopen-submit" @submit="submit">
    <LabelledField :label="t('finance.yearClose.reason')">
      <TextAreaInput v-model="reason" :rows="3" maxlength="1000" data-testid="finance-year-reason"/>
    </LabelledField>
  </FormDialog>
</template>
