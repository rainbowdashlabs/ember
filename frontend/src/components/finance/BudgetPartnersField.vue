/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {FinanceSharePartner} from '@/api/generated/schema'
import {listBudgetPartners, listSharePartners} from '@/api/financeFederation'

/**
 * The partner stations a budget is given to, among those the finances are shared with. The model stays null
 * until a box is changed, so saving the budget leaves the partners as they were unless they were changed here.
 * Nothing shows while there is no partner to give it to.
 */
const givenTo = defineModel<number[] | null>({required: true})

const props = defineProps<{
  /** The budget, or nothing for one not saved yet. */
  budgetId: number | null
}>()

const {t} = useI18n()
const partners = ref<FinanceSharePartner[]>([])
const current = ref<number[]>([])

watch(() => props.budgetId, async budgetId => {
  const [loadedPartners, loadedGiven] = await Promise.all([
    listSharePartners().catch(() => []),
    budgetId === null ? Promise.resolve([]) : listBudgetPartners(budgetId).catch(() => []),
  ])
  partners.value = loadedPartners
  current.value = loadedGiven
}, {immediate: true})

function toggle(partnerId: number, checked: boolean) {
  const base = givenTo.value ?? current.value
  givenTo.value = checked ? [...base.filter(id => id !== partnerId), partnerId] : base.filter(id => id !== partnerId)
}

function isGiven(partnerId: number): boolean {
  return (givenTo.value ?? current.value).includes(partnerId)
}
</script>

<template>
  <LabelledField v-if="partners.length > 0" :label="t('finance.federation.give')" :help="t('finance.federation.giveHelp')">
    <div class="space-y-1" data-testid="finance-budget-partners">
      <label v-for="partner in partners" :key="partner.partnerId" class="flex items-center gap-2 text-sm">
        <CheckboxInput :model-value="isGiven(partner.partnerId)" :data-testid="`finance-budget-partner-${partner.partnerId}`"
                       @update:model-value="checked => toggle(partner.partnerId, checked)"/>
        <span>{{ partner.name }}</span>
      </label>
      <MutedText tag="p" size="sm">{{ t('finance.federation.giveNotice') }}</MutedText>
    </div>
  </LabelledField>
</template>
