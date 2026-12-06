/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {BookingLine, FinanceFund} from '@/api/generated/schema'
import {moveBookingsToFund} from '@/api/finance'
import FormDialog from '@/components/feedback/FormDialog.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {useDialogForm} from '@/composables/useDialogForm'

/** Moves a booking of an account with more than one fund to another of its funds, for whoever keeps the books of the whole account. */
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

const {running, failure, run: move} = useDialogForm(open, () => {
  target.value = choices.value[0]?.id ?? null
}, async () => {
  if (!props.line || target.value === null) return false
  await moveBookingsToFund(props.accountId, target.value, [props.line.booking.id])
}, () => props.onMoved())
</script>

<template>
  <FormDialog v-model="open" :title="t('finance.funds.moveTitle', {number: line?.booking.number ?? ''})" :submit-icon="['fas', 'arrow-right-arrow-left']"
              :submit-label="t('finance.funds.move')" :failure="failure" :running="running" :disabled="target === null"
              submit-testid="finance-booking-move-submit" @submit="move">
    <LabelledField :label="t('finance.funds.moveTo')">
      <SelectInput v-model="targetValue" data-testid="finance-booking-move-target">
        <option v-for="fund in choices" :key="fund.id" :value="fund.id">{{ fund.name }}</option>
      </SelectInput>
    </LabelledField>
  </FormDialog>
</template>
