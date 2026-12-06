/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {AccountKind, type AccountSetup, type FinanceHolder} from '@/api/generated/schema'
import {createAccount, updateAccount} from '@/api/finance'
import {ACCOUNT_KIND_ORDER} from '@/components/finance/accounts'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {accountDraft, accountRequest, type AccountDraft} from './accountDraft'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import AccountAudienceFields from './AccountAudienceFields.vue'
import BankFields from './BankFields.vue'

/**
 * Adds an account, or changes one: the holder it belongs to, its name and kind, the bank details of a
 * bank account, and who keeps its books and who reads it. The bank details show for a bank account
 * only, and are not sent for any other kind.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  /** The account to change, or nothing to add a new one. */
  setup?: AccountSetup | null
  holders: FinanceHolder[]
  choices: AudienceChoices
  onSaved: () => Promise<void> | void
}>()

const {t} = useI18n()
const draft = ref<AccountDraft>(accountDraft(null, []))

const holderId = computed({
  get: () => draft.value.holderId,
  set: (value: string | number | null | undefined) => { draft.value.holderId = value === null || value === undefined || value === '' ? null : Number(value) },
})

const kind = computed({
  get: () => draft.value.kind,
  set: (value: string | number | null | undefined) => { draft.value.kind = ACCOUNT_KIND_ORDER.find(option => option === value) ?? AccountKind.BANK },
})

const complete = computed(() => draft.value.holderId !== null && draft.value.name.trim() !== '')

const {running: saving, failure, run: submit, clearError} = useAsyncAction(async () => {
  const {holderId: holder} = draft.value
  if (holder === null) return
  const request = accountRequest({...draft.value, holderId: holder})
  if (props.setup) await updateAccount(props.setup.account.id, request)
  else await createAccount(request)
  open.value = false
  await props.onSaved()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  draft.value = accountDraft(props.setup, props.holders)
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4">
      <SubHeader>{{ setup ? t('finance.setup.accounts.edit') : t('finance.setup.accounts.create') }}</SubHeader>
      <div class="grid gap-4 sm:grid-cols-2">
        <LabelledField :label="t('finance.account.holder')">
          <SelectInput v-model="holderId" data-testid="finance-account-holder">
            <option :value="null" disabled>{{ t('finance.setup.accounts.pickHolder') }}</option>
            <option v-for="holder in holders" :key="holder.id" :value="holder.id">{{ holder.name }}</option>
          </SelectInput>
        </LabelledField>
        <LabelledField :label="t('finance.account.kind')">
          <SelectInput v-model="kind" data-testid="finance-account-kind">
            <option v-for="option in ACCOUNT_KIND_ORDER" :key="option" :value="option">{{ t(`finance.kind.${option}`) }}</option>
          </SelectInput>
        </LabelledField>
      </div>
      <LabelledField help-as-hint :label="t('finance.account.name')" :help="t('finance.setup.accounts.nameHelp')">
        <TextInput v-model="draft.name" maxlength="200" data-testid="finance-account-name"/>
      </LabelledField>
      <BankFields v-if="draft.kind === AccountKind.BANK" v-model:iban="draft.iban" v-model:bic="draft.bic" v-model:bank-name="draft.bankName"/>
      <AccountAudienceFields v-model:bookkeepers="draft.bookkeepers" v-model:viewers="draft.viewers" v-model:open-to-members="draft.openToMembers"
                             :choices="choices"/>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="saving || !complete" :icon="setup ? ['fas', 'floppy-disk'] : ['fas', 'plus']"
                       data-testid="finance-account-submit" @click="submit">
          {{ setup ? t('common.save') : t('finance.setup.accounts.create') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
