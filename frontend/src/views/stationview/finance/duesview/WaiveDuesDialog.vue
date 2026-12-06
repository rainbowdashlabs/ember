/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceDuesEntry} from '@/api/generated/schema'
import {waiveDues} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import HintIcon from '@/components/typography/HintIcon.vue'

/** Lets open dues go, with a reason the member reads as well. */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  entry: FinanceDuesEntry | null
  onWaived: () => Promise<void> | void
}>()

const {t} = useI18n()
const reason = ref('')

const {running, failure, run: waive, clearError} = useAsyncAction(async () => {
  if (!props.entry) return
  await waiveDues(props.entry.id, reason.value.trim())
  open.value = false
  await props.onWaived()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  reason.value = ''
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div v-if="entry" class="space-y-4">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.dues.waiveTitle') }}</SubHeader>
        <HintIcon :text="t('finance.dues.waiveHint')"/>
      </div>
      <LabelledField :label="t('finance.dues.reason')" hint>
        <TextInput v-model="reason" maxlength="500" data-testid="finance-dues-waive-reason"/>
      </LabelledField>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'hand']" :disabled="running" data-testid="finance-dues-waive-submit" @click="waive">
          {{ t('finance.dues.waive') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
