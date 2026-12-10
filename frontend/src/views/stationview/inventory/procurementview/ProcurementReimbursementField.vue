/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {GearReimbursement, ProcurementResponse} from '@/api/generated/schema'
import {procurement} from '@/api'
import ProcurementReimbursementLine from './ProcurementReimbursementLine.vue'
import {gearReimbursementLabel} from './procurementFinances'

/**
 * The paid reimbursement of the member who bought an order's gear, which pays for it instead of an invoice. The
 * reimbursements offered are the paid ones the reader handles or whose whole account they keep the books of; naming
 * one shares its amount out as the prices of every order naming it and lets an invoice the order named go.
 */
const props = defineProps<{
  entry: ProcurementResponse
  running: boolean
}>()

const emit = defineEmits<{
  act: [change: () => Promise<unknown>]
}>()

const {t} = useI18n()

const choices = ref<GearReimbursement[]>([])
const picked = ref('')

const link = () => emit('act', () => procurement.linkReimbursement(props.entry.id, Number(picked.value)))
const unlink = () => emit('act', () => procurement.unlinkReimbursement(props.entry.id))

onMounted(() => {
  void procurement.listReimbursementChoices()
    .then(loaded => { choices.value = loaded })
    .catch(() => { choices.value = [] })
})
</script>

<template>
  <div class="space-y-2">
    <div v-if="entry.reimbursement" class="flex items-center justify-between gap-2 flex-wrap">
      <ProcurementReimbursementLine :reimbursement="entry.reimbursement"/>
      <SecondaryButton :disabled="running" data-testid="procurement-reimbursement-unlink" @click="unlink">
        {{ t('procurement.invoiceUnlink') }}
      </SecondaryButton>
    </div>
    <LabelledField :label="t('procurement.reimbursementPick')" :help="t('procurement.reimbursementPickHint')">
      <MutedText v-if="choices.length === 0" data-testid="procurement-reimbursement-none">{{ t('procurement.reimbursementNone') }}</MutedText>
      <div v-else class="flex gap-2">
        <SelectInput v-model="picked" data-testid="procurement-reimbursement-pick">
          <option value="">{{ t('procurement.reimbursementChoose') }}</option>
          <option v-for="choice in choices" :key="choice.id" :value="String(choice.id)">{{ gearReimbursementLabel(choice) }}</option>
        </SelectInput>
        <PrimaryButton :disabled="running || !picked" data-testid="procurement-reimbursement-link" @click="link">
          {{ t('procurement.invoiceLinkAction') }}
        </PrimaryButton>
      </div>
    </LabelledField>
  </div>
</template>
