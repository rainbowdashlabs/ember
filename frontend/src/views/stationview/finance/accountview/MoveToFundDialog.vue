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

/**
 * Moves one booking or several of an account with more than one fund to another of its funds, for whoever keeps the books
 * of the whole account. Bookings already on the chosen fund stay where they are; with one booking, its own fund is not
 * offered.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  accountId: number
  lines: readonly BookingLine[]
  funds: readonly FinanceFund[]
  onMoved: () => Promise<void> | void
}>()

const {t} = useI18n()
const target = ref<number | null>(null)
const single = computed(() => props.lines.length === 1 ? props.lines[0] ?? null : null)
const choices = computed(() => props.funds.filter(fund => !fund.archived && fund.id !== single.value?.booking.fundId))
const moving = computed(() => props.lines.filter(line => line.booking.fundId !== target.value).map(line => line.booking.id))
const title = computed(() => single.value
  ? t('finance.funds.moveTitle', {number: single.value.reference})
  : t('finance.funds.moveSeveralTitle', {count: props.lines.length}))

const {running, failure, run: move} = useDialogForm(open, () => {
  target.value = choices.value[0]?.id ?? null
}, async () => {
  if (target.value === null || moving.value.length === 0) return false
  await moveBookingsToFund(props.accountId, target.value, moving.value)
}, () => props.onMoved())
</script>

<template>
  <FormDialog v-model="open" :title="title" :submit-icon="['fas', 'arrow-right-arrow-left']"
              :submit-label="t('finance.funds.move')" :failure="failure" :running="running" :disabled="target === null || moving.length === 0"
              submit-testid="finance-booking-move-submit" @submit="move">
    <LabelledField :label="t('finance.funds.moveTo')">
      <SelectInput v-model="target" data-testid="finance-booking-move-target">
        <option v-for="fund in choices" :key="fund.id" :value="fund.id">{{ fund.name }}</option>
      </SelectInput>
    </LabelledField>
  </FormDialog>
</template>
