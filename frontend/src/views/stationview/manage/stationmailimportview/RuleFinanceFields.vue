/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {InvoiceDirection, type FinanceCategory} from '@/api/generated/schema'
import {invoiceCategories} from '@/components/finance/invoices'
import type {RuleAccountChoice} from './ruleTarget'

/**
 * What a rule filing into the finance inbox gives every invoice it files: whether it was received or sent, and
 * optionally the account and category it starts with. The categories follow the direction, and archived ones
 * are left out unless the rule already names one. A current account or category the list does not hold stays
 * on offer under a placeholder, so saving the rule unchanged keeps it.
 */
const direction = defineModel<InvoiceDirection>('direction', {required: true})
const accountId = defineModel<number | null>('accountId', {required: true})
const categoryId = defineModel<number | null>('categoryId', {required: true})

const props = defineProps<{
  /** The accounts the reader may name, the rule's own among them. */
  accounts: readonly RuleAccountChoice[]
  categories: readonly FinanceCategory[]
  /** The category the rule names now, kept on offer even when archived. */
  currentCategory: number | null
}>()

const {t} = useI18n()
const DIRECTIONS = [InvoiceDirection.INCOMING, InvoiceDirection.OUTGOING]
const categoryChoices = computed(() => invoiceCategories(props.categories, direction.value, props.currentCategory))
/** The rule's current category where the list does not hold it, such as one the reader cannot read. */
const missingCategory = computed(() => props.currentCategory !== null
  && !categoryChoices.value.some(choice => choice.id === props.currentCategory) ? props.currentCategory : null)

function idOf(value: string | number | null | undefined): number | null {
  return value === null || value === undefined || value === '' ? null : Number(value)
}

const chosenDirection = computed({
  get: () => direction.value,
  set: (value: string | number | null | undefined) => {
    const next = DIRECTIONS.find(option => option === value) ?? InvoiceDirection.INCOMING
    direction.value = next
    const keeps = invoiceCategories(props.categories, next, props.currentCategory).some(choice => choice.id === categoryId.value)
    if (!keeps) categoryId.value = null
  },
})
const chosenAccount = computed({get: () => accountId.value, set: value => { accountId.value = idOf(value) }})
const chosenCategory = computed({get: () => categoryId.value, set: value => { categoryId.value = idOf(value) }})
</script>

<template>
  <div class="space-y-3">
    <MutedText size="sm" tag="p">{{ t('mailImport.rule.financeHint') }}</MutedText>
    <div class="grid grid-cols-1 sm:grid-cols-3 gap-3">
      <LabelledField :label="t('mailImport.rule.financeDirection')">
        <SelectInput v-model="chosenDirection" data-testid="rule-finance-direction">
          <option v-for="option in DIRECTIONS" :key="option" :value="option">{{ t(`mailImport.rule.directionName.${option}`) }}</option>
        </SelectInput>
      </LabelledField>
      <LabelledField :label="t('mailImport.rule.financeAccount')">
        <SelectInput v-model="chosenAccount" data-testid="rule-finance-account">
          <option :value="null">{{ t('mailImport.rule.noAccount') }}</option>
          <option v-for="account in accounts" :key="account.id" :value="account.id">
            {{ account.name ?? t('mailImport.rule.currentAccount') }}
          </option>
        </SelectInput>
      </LabelledField>
      <LabelledField :label="t('mailImport.rule.financeCategory')">
        <SelectInput v-model="chosenCategory" data-testid="rule-finance-category">
          <option :value="null">{{ t('mailImport.rule.noCategory') }}</option>
          <option v-if="missingCategory !== null" :value="missingCategory">{{ t('mailImport.rule.currentCategory') }}</option>
          <option v-for="choice in categoryChoices" :key="choice.id" :value="choice.id">{{ choice.label }}</option>
        </SelectInput>
      </LabelledField>
    </div>
  </div>
</template>
