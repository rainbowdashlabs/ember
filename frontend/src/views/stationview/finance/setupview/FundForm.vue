/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import type {FinanceHolder, FundRequest, FundSetup} from '@/api/generated/schema'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import RestrictionPicker from '@/components/input/RestrictionPicker.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import type {AudienceChoices} from '@/components/finance/audienceChoices'
import {centsAsInput, parseEuro} from '@/components/finance/money'
import {emptyRestriction, toRestriction} from '@/components/input/restriction'
import type {RestrictionSelection} from '@/api/types'

/**
 * A fund as it is entered: its name, the holder its money belongs to, its share of the account's opening balance, and
 * the people who keep its books or read it without seeing the rest of the account.
 */
const props = defineProps<{
  /** The fund to change, or nothing for a new one. */
  fund: FundSetup | null
  holders: readonly FinanceHolder[]
  choices: AudienceChoices
  busy: boolean
}>()

const emit = defineEmits<{
  save: [request: FundRequest]
  cancel: []
}>()

const {t} = useI18n()
const name = ref('')
const holderId = ref<number | null>(null)
const opening = ref('')
const bookkeepers = ref<RestrictionSelection>(emptyRestriction())
const viewers = ref<RestrictionSelection>(emptyRestriction())
const openingCents = computed(() => opening.value.trim() === '' ? 0 : parseEuro(opening.value))
const complete = computed(() => name.value.trim() !== '' && holderId.value !== null && openingCents.value !== null)
const holderValue = computed({
  get: () => holderId.value,
  set: (value: string | number | null | undefined) => { holderId.value = value === null || value === undefined || value === '' ? null : Number(value) },
})

watch(() => props.fund, fund => {
  name.value = fund?.fund.name ?? ''
  holderId.value = fund?.fund.holderId ?? null
  opening.value = fund ? centsAsInput(fund.fund.openingBalanceCents) : ''
  bookkeepers.value = fund ? toRestriction(fund.bookkeepers) : emptyRestriction()
  viewers.value = fund ? toRestriction(fund.viewers) : emptyRestriction()
}, {immediate: true})

function save() {
  if (!complete.value || holderId.value === null) return
  emit('save', {
    name: name.value.trim(), holderId: holderId.value, openingBalanceCents: openingCents.value ?? 0,
    bookkeepers: bookkeepers.value, viewers: viewers.value,
  })
}
</script>

<template>
  <div class="space-y-4" data-testid="finance-fund-form">
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.funds.name')">
        <TextInput v-model="name" maxlength="100" data-testid="finance-fund-name"/>
      </LabelledField>
      <LabelledField :label="t('finance.funds.holder')">
        <SelectInput v-model="holderValue" data-testid="finance-fund-holder">
          <option :value="null" disabled>{{ t('finance.funds.pickHolder') }}</option>
          <option v-for="holder in holders" :key="holder.id" :value="holder.id">{{ holder.name }}</option>
        </SelectInput>
      </LabelledField>
    </div>
    <LabelledField help-as-hint :label="t('finance.funds.opening')" :help="t('finance.funds.openingHelp')">
      <TextInput v-model="opening" inputmode="decimal" autocomplete="off" data-testid="finance-fund-opening"/>
    </LabelledField>
    <LabelledField help-as-hint :label="t('finance.funds.bookkeepers')" :help="t('finance.funds.bookkeepersHelp')">
      <RestrictionPicker v-model="bookkeepers" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                         show-members :empty-text="t('finance.funds.onlyWhole')" data-testid="finance-fund-bookkeepers"/>
    </LabelledField>
    <LabelledField help-as-hint :label="t('finance.funds.viewers')" :help="t('finance.funds.viewersHelp')">
      <RestrictionPicker v-model="viewers" :groups="choices.groups" :tags="choices.tags" :members="choices.members"
                         show-members :empty-text="t('finance.funds.onlyWhole')" data-testid="finance-fund-viewers"/>
    </LabelledField>
    <ButtonRow pair align="end">
      <SecondaryButton @click="emit('cancel')">{{ t('common.cancel') }}</SecondaryButton>
      <PrimaryButton :icon="['fas', 'check']" :disabled="busy || !complete" data-testid="finance-fund-save" @click="save">{{ t('common.save') }}</PrimaryButton>
    </ButtonRow>
  </div>
</template>
