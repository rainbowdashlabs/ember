/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceDuesEntry} from '@/api/generated/schema'
import {waiveDues} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import {useDialogForm} from '@/composables/useDialogForm'

/** Lets open dues go, with a reason the member reads as well. */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  entry: FinanceDuesEntry | null
  onWaived: () => Promise<void> | void
}>()

const {t} = useI18n()
const reason = ref('')

const {running, failure, run: waive} = useDialogForm(open, () => {
  reason.value = ''
}, async () => {
  if (!props.entry) return false
  await waiveDues(props.entry.id, reason.value.trim())
}, () => props.onWaived())
</script>

<template>
  <FormDialog v-model="open" :ready="entry !== null" :title="t('finance.dues.waiveTitle')" :hint="t('finance.dues.waiveHint')"
              :submit-icon="['fas', 'hand']" :submit-label="t('finance.dues.waive')" :failure="failure" :running="running"
              submit-testid="finance-dues-waive-submit" @submit="waive">
    <LabelledField :label="t('finance.dues.reason')" hint>
      <TextInput v-model="reason" maxlength="500" data-testid="finance-dues-waive-reason"/>
    </LabelledField>
  </FormDialog>
</template>
