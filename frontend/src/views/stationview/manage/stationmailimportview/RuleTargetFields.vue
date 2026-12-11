/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import RuleFinanceFields from './RuleFinanceFields.vue'
import {listCategories, listReadableAccounts} from '@/api/finance'
import {MailRuleTarget, type FinanceCategory, type InvoiceDirection, type ReadableAccount, type RuleResponse} from '@/api/generated/schema'
import {ruleAccountChoices} from './ruleTarget'

/**
 * Where a rule files: into the documents or into the finance inbox, and for the inbox what every invoice starts
 * with. The accounts and categories are fetched here; without them a finance rule still files into the inbox,
 * only without defaults, so a station whose finances cannot be read offers none.
 */
const target = defineModel<MailRuleTarget>('target', {required: true})
const direction = defineModel<InvoiceDirection>('direction', {required: true})
const accountId = defineModel<number | null>('accountId', {required: true})
const categoryId = defineModel<number | null>('categoryId', {required: true})

const props = defineProps<{
  /** The targets the station can file into, the rule's own among them. */
  targets: readonly MailRuleTarget[]
  /** The rule being changed, whose account and category stay on offer, or null for a new one. */
  rule: RuleResponse | null
}>()

const {t} = useI18n()

const readableAccounts = ref<ReadableAccount[]>([])
const categories = ref<FinanceCategory[]>([])
const accountChoices = computed(() => ruleAccountChoices(readableAccounts.value, props.rule?.financeAccountId ?? null))

async function loadFinanceChoices() {
  if (!props.targets.includes(MailRuleTarget.FINANCE_INBOX)) return
  const [accounts, loadedCategories] = await Promise.all([
    listReadableAccounts().catch(() => []),
    listCategories().catch(() => []),
  ])
  readableAccounts.value = accounts
  categories.value = loadedCategories
}

const chosenTarget = computed({
  get: () => target.value,
  set: (value: string | number | null | undefined) => {
    target.value = props.targets.find(option => option === value) ?? target.value
  },
})

void loadFinanceChoices()
</script>

<template>
  <div class="space-y-3">
    <LabelledField :label="t('mailImport.rule.target')">
      <SelectInput v-model="chosenTarget" data-testid="rule-target">
        <option v-for="option in targets" :key="option" :value="option">{{ t(`mailImport.rule.targetName.${option}`) }}</option>
      </SelectInput>
    </LabelledField>
    <RuleFinanceFields
        v-if="target === MailRuleTarget.FINANCE_INBOX"
        v-model:account-id="accountId"
        v-model:category-id="categoryId"
        v-model:direction="direction"
        :accounts="accountChoices"
        :categories="categories"
        :current-category="rule?.financeCategoryId ?? null"
    />
  </div>
</template>
