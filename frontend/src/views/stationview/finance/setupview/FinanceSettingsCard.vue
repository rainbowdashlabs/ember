/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {BudgetVisibility, type FinanceSettingsResponse, type ProfileField} from '@/api/generated/schema'
import {saveFinanceSettings} from '@/api/finance'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {monthName} from '@/util/format'
import AddressFieldsPicker from './AddressFieldsPicker.vue'

/**
 * The station's finance settings: the month its financial years start in, who sees the budget plan, and the
 * profile fields, in order, that the address on the donation receipts members draw themselves is read from. All
 * of it is saved together.
 */
const props = defineProps<{
  settings: FinanceSettingsResponse
  /** The station's text profile fields, the ones the address can be read from. */
  textFields: readonly Pick<ProfileField, 'id' | 'name'>[]
  onSaved: (settings: FinanceSettingsResponse) => void
}>()

const {t} = useI18n()
const MONTHS = Array.from({length: 12}, (_, index) => index + 1)
const VISIBILITIES = [BudgetVisibility.ACCOUNT_READERS, BudgetVisibility.MEMBERS, BudgetVisibility.PUBLIC]
const month = ref(props.settings.yearStartMonth)
const visibility = ref<BudgetVisibility>(props.settings.budgetVisibility)
const addressFieldIds = ref<number[]>([...props.settings.addressFieldIds])

watch(() => props.settings, settings => {
  month.value = settings.yearStartMonth
  visibility.value = settings.budgetVisibility
  addressFieldIds.value = [...settings.addressFieldIds]
})

const monthValue = computed({
  get: () => month.value,
  set: (value: string | number | null | undefined) => { month.value = Number(value) || 1 },
})

const visibilityValue = computed({
  get: () => visibility.value,
  set: (value: string | number | null | undefined) => { visibility.value = VISIBILITIES.find(option => option === value) ?? BudgetVisibility.ACCOUNT_READERS },
})

const addressChanged = computed(() => addressFieldIds.value.join(',') !== props.settings.addressFieldIds.join(','))
const changed = computed(() => month.value !== props.settings.yearStartMonth || visibility.value !== props.settings.budgetVisibility || addressChanged.value)

const {running: saving, failure, run: save} = useAsyncAction(async () => {
  props.onSaved(await saveFinanceSettings({yearStartMonth: month.value, budgetVisibility: visibility.value, addressFieldIds: addressFieldIds.value}))
})
</script>

<template>
  <NeutralContainer class="space-y-4">
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField help-as-hint :label="t('finance.settings.yearStart')" :help="t('finance.settings.yearStartHelp')">
        <SelectInput v-model="monthValue" data-testid="finance-year-start">
          <option v-for="option in MONTHS" :key="option" :value="option">{{ monthName(option) }}</option>
        </SelectInput>
      </LabelledField>
      <LabelledField help-as-hint :label="t('finance.settings.visibility')" :help="t('finance.settings.visibilityHelp')">
        <SelectInput v-model="visibilityValue" data-testid="finance-budget-visibility">
          <option v-for="option in VISIBILITIES" :key="option" :value="option">{{ t(`finance.settings.visibilityName.${option}`) }}</option>
        </SelectInput>
      </LabelledField>
    </div>
    <Alert v-if="visibility === BudgetVisibility.PUBLIC" variant="info" data-testid="finance-budget-public-hint">
      {{ t('finance.settings.publicBlock') }}
    </Alert>
    <AddressFieldsPicker v-model="addressFieldIds" :fields="textFields"/>
    <FailureAlert :failure="failure"/>
    <ButtonRow align="end">
      <PrimaryButton :icon="['fas', 'floppy-disk']" :disabled="saving || !changed" data-testid="finance-settings-save" @click="save">
        {{ t('common.save') }}
      </PrimaryButton>
    </ButtonRow>
  </NeutralContainer>
</template>
