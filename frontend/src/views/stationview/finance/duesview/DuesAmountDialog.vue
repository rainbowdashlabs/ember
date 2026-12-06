/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceDuesEntry} from '@/api/generated/schema'
import {changeDuesAmount} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {centsAsInput, formatCents, parseEuro} from '@/components/finance/money'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * Changes what one member owes under a plan: whoever keeps the books sets the least the member owes, which a higher
 * amount the member chose keeps; a member sets their own amount where the plan lets them choose, never below that
 * least, which the field then shows.
 */
const open = defineModel<boolean>({required: true})

const props = withDefaults(defineProps<{
  entry: FinanceDuesEntry | null
  onChanged: () => Promise<void> | void
  /** The least the amount may be, in cents; any amount above zero where left out. */
  minimumCents?: number
  /** How the amount is stored, the bookkeepers' change of the least owed where left out. */
  save?: (entryId: number, amountCents: number) => Promise<unknown>
  /** Whether the member's own amount is set rather than the least they owe. */
  own?: boolean
}>(), {minimumCents: 1, save: changeDuesAmount, own: false})

const {t} = useI18n()
const amount = ref('')
const cents = computed(() => parseEuro(amount.value))
/** The least the member may pay where they set their own amount, or what they chose above the least set here. */
const hint = computed(() => {
  if (props.own) return t('finance.dues.atLeast', {amount: formatCents(props.minimumCents)})
  const entry = props.entry
  return entry && entry.amountCents > entry.minimumCents ? t('finance.dues.chosenMore', {amount: formatCents(entry.amountCents)}) : undefined
})
const valid = computed(() => cents.value !== null && cents.value > 0 && cents.value >= props.minimumCents)

const {running, failure, run: save, clearError} = useAsyncAction(async () => {
  if (!props.entry || cents.value === null) return
  await props.save(props.entry.id, cents.value)
  open.value = false
  await props.onChanged()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  amount.value = props.entry ? centsAsInput(props.own ? props.entry.amountCents : props.entry.minimumCents) : ''
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="sm">
    <div v-if="entry" class="space-y-4">
      <SubHeader>{{ t('finance.dues.changeAmount') }}</SubHeader>
      <LabelledField help-as-hint :label="entry.memberName" :help="hint">
        <TextInput v-model="amount" inputmode="decimal" autocomplete="off" data-testid="finance-dues-amount"/>
      </LabelledField>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'check']" :disabled="running || !valid" data-testid="finance-dues-amount-save" @click="save">
          {{ t('common.save') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
