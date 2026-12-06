/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {BookingLine, FinanceFund} from '@/api/generated/schema'
import {moveBookingsToFund} from '@/api/finance'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'

/** Moves a booking of a split account to another of its funds, for whoever keeps the books of the whole account. */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  accountId: number
  line: BookingLine | null
  funds: readonly FinanceFund[]
  onMoved: () => Promise<void> | void
}>()

const {t} = useI18n()
const target = ref<number | null>(null)
const choices = computed(() => props.funds.filter(fund => !fund.archived && fund.id !== props.line?.booking.fundId))
const targetValue = computed({
  get: () => target.value,
  set: (value: string | number | null | undefined) => { target.value = value === null || value === undefined || value === '' ? null : Number(value) },
})

const {running, failure, run: move, clearError} = useAsyncAction(async () => {
  if (!props.line || target.value === null) return
  await moveBookingsToFund(props.accountId, target.value, [props.line.booking.id])
  open.value = false
  await props.onMoved()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  target.value = choices.value[0]?.id ?? null
})
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <SubHeader>{{ t('finance.funds.moveTitle', {number: line?.booking.number ?? ''}) }}</SubHeader>
      <LabelledField :label="t('finance.funds.moveTo')">
        <SelectInput v-model="targetValue" data-testid="finance-booking-move-target">
          <option v-for="fund in choices" :key="fund.id" :value="fund.id">{{ fund.name }}</option>
        </SelectInput>
      </LabelledField>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'arrow-right-arrow-left']" :disabled="running || target === null" data-testid="finance-booking-move-submit" @click="move">
          {{ t('finance.funds.move') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
