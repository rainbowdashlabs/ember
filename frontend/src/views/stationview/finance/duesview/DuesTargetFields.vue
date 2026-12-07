/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts" generic="T extends DuesTargetDraft">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {InvoiceDirection, type FinanceAccount, type FinanceCategory, type FinanceReachedPartnerAccount} from '@/api/generated/schema'
import {getFederatedSettings} from '@/api/financeFederation'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FundSelect from '@/components/finance/FundSelect.vue'
import type {DuesTargetDraft, DuesTargetOwner} from '@/components/finance/dues'
import {invoiceCategories} from '@/components/finance/invoices'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * Where a dues plan or a standing fee is paid and on which category: an own account with its fund and a category of the
 * station, or an account a partner station shares, whose categories are the partner's and are read from it once it is
 * chosen. The account of an existing plan or fee stays.
 */
const draft = defineModel<T>({required: true})

const props = defineProps<{
  /** The plan or fee whose target is shown, fixed; nothing for a new one. */
  plan: DuesTargetOwner | null
  /** The own accounts the reader keeps the books of. */
  accounts: readonly FinanceAccount[]
  /** The accounts of partner stations the reader keeps the books of. */
  partners: readonly FinanceReachedPartnerAccount[]
  /** The station's own categories. */
  categories: readonly FinanceCategory[]
}>()

const {t} = useI18n()
const accountChoices = computed(() => props.accounts.filter(account => !account.archived || account.id === props.plan?.accountId))
const partnerCategories = ref<FinanceCategory[]>([])
const categoryChoices = computed(() => draft.value.partnerAccountId === null
  ? invoiceCategories(props.categories, InvoiceDirection.OUTGOING, props.plan?.categoryId ?? null)
  : invoiceCategories(partnerCategories.value, InvoiceDirection.OUTGOING, props.plan?.partnerCategoryId ?? null))
function idOf(value: string | number | null | undefined): number | null {
  return value === null || value === undefined || value === '' ? null : Number(value)
}

const PARTNER = 'partner-'
const accountValue = computed({
  get: () => draft.value.partnerAccountId !== null ? `${PARTNER}${draft.value.partnerAccountId}` : draft.value.accountId,
  set: value => {
    const text = String(value ?? '')
    const partner = text.startsWith(PARTNER) ? Number(text.slice(PARTNER.length)) : null
    if (partner !== draft.value.partnerAccountId) draft.value.categoryId = null
    draft.value.partnerAccountId = partner
    draft.value.accountId = partner === null ? idOf(value) : null
  },
})

const loadingCategories = useAsyncAction(async (partnerAccountId: number) => {
  const partner = props.partners.find(entry => entry.id === partnerAccountId)
  partnerCategories.value = partner ? (await getFederatedSettings(partner.stationUid, partner.accountUid)).categories : []
})
const categoryValue = computed({get: () => draft.value.categoryId, set: value => { draft.value.categoryId = idOf(value) }})

watch(() => draft.value.partnerAccountId, partnerAccountId => {
  partnerCategories.value = []
  if (partnerAccountId !== null) void loadingCategories.run(partnerAccountId)
}, {immediate: true})
</script>

<template>
        <LabelledField help-as-hint :label="t('finance.dues.account')" :help="plan ? undefined : t('finance.dues.accountHelp')">
          <SelectInput v-model="accountValue" :disabled="plan !== null" data-testid="finance-dues-plan-account">
            <option :value="null" disabled>{{ t('finance.bookings.pickAccount') }}</option>
            <option v-for="account in accountChoices" :key="account.id" :value="account.id">{{ account.name }}</option>
            <optgroup v-if="partners.length > 0" :label="t('finance.dues.partnerAccounts')">
              <option v-for="partner in partners" :key="`p${partner.id}`" :value="`${PARTNER}${partner.id}`">{{ partner.name }} ({{ partner.stationName }})</option>
            </optgroup>
          </SelectInput>
        </LabelledField>
        <Alert v-if="draft.partnerAccountId !== null" variant="info" class="sm:col-span-2" data-testid="finance-dues-plan-partner-hint">
          {{ t('finance.dues.partnerHint') }}
        </Alert>
        <FailureAlert :failure="loadingCategories.failure.value"/>
        <FundSelect v-if="!plan && draft.partnerAccountId === null" v-model="draft.fundId" :account-id="draft.accountId" kept-only test-id="finance-dues-plan-fund"/>
        <LabelledField :label="t('finance.dues.category')">
          <SelectInput v-model="categoryValue" data-testid="finance-dues-plan-category">
            <option :value="null" disabled>{{ t('finance.budgets.pickCategory') }}</option>
            <option v-for="choice in categoryChoices" :key="choice.id" :value="choice.id">{{ choice.label }}</option>
          </SelectInput>
        </LabelledField>
</template>
