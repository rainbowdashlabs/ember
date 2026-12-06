/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import ToggleSwitch from '@/components/input/toggle/ToggleSwitch.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {CategoryDirection, ReceiptKind, type FinanceCategory} from '@/api/generated/schema'
import {createCategory, updateCategory} from '@/api/finance'
import {CATEGORY_DIRECTION_ORDER, parentChoices} from '@/components/finance/categories'
import {useAsyncAction} from '@/composables/useAsyncAction'

/**
 * Adds a category, or changes one: its name, whether money comes in, goes out or both, and the
 * category it sits below. Categories go one level deep, so only top-level ones are offered as a
 * parent, and a category that already has others below it stays at the top. A parent archived since
 * is still offered, marked as archived, so saving the category unchanged keeps it where it is.
 * A category taking money in can hold donations, for which donation receipts are offered, and sets
 * what such a receipt confirms: a gift of money or a membership fee.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  /** The category to change, or nothing to add a new one. */
  category?: FinanceCategory | null
  categories: FinanceCategory[]
  onSaved: () => Promise<void> | void
}>()

const {t} = useI18n()
const name = ref('')
const direction = ref<CategoryDirection>(CategoryDirection.EXPENSE)
const parentId = ref<number | null>(null)
const donation = ref(false)
const receiptKind = ref<string>(ReceiptKind.DONATION)
const takesIncome = computed(() => direction.value !== CategoryDirection.EXPENSE)

const parents = computed(() => parentChoices(props.categories, props.category))
const holdsOthers = computed(() => props.category != null && props.categories.some(other => other.parentId === props.category?.id))

const parentValue = computed({
  get: () => parentId.value,
  set: (value: string | number | null | undefined) => { parentId.value = value === null || value === undefined || value === '' ? null : Number(value) },
})

const directionValue = computed({
  get: () => direction.value,
  set: (value: string | number | null | undefined) => { direction.value = CATEGORY_DIRECTION_ORDER.find(option => option === value) ?? CategoryDirection.EXPENSE },
})

const {running: saving, failure, run: submit, clearError} = useAsyncAction(async () => {
  const request = {name: name.value.trim(), direction: direction.value, parentId: parentId.value, donation: takesIncome.value && donation.value,
    receiptKind: receiptKind.value === ReceiptKind.MEMBERSHIP_FEE ? ReceiptKind.MEMBERSHIP_FEE : ReceiptKind.DONATION}
  if (props.category) await updateCategory(props.category.id, request)
  else await createCategory(request)
  open.value = false
  await props.onSaved()
})

watch(open, isOpen => {
  if (!isOpen) return
  clearError()
  name.value = props.category?.name ?? ''
  direction.value = props.category?.direction ?? CategoryDirection.EXPENSE
  parentId.value = props.category?.parentId ?? null
  donation.value = props.category?.donation ?? false
  receiptKind.value = props.category?.receiptKind ?? ReceiptKind.DONATION
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="md">
    <div class="space-y-4">
      <SubHeader>{{ category ? t('finance.setup.categories.edit') : t('finance.setup.categories.create') }}</SubHeader>
      <LabelledField :label="t('finance.category.name')">
        <TextInput v-model="name" maxlength="200" data-testid="finance-category-name"/>
      </LabelledField>
      <LabelledField help-as-hint :label="t('finance.category.direction')" :help="t('finance.setup.categories.directionHelp')">
        <SelectInput v-model="directionValue" data-testid="finance-category-direction">
          <option v-for="option in CATEGORY_DIRECTION_ORDER" :key="option" :value="option">{{ t(`finance.direction.${option}`) }}</option>
        </SelectInput>
      </LabelledField>
      <LabelledField help-as-hint :label="t('finance.category.parent')" :help="holdsOthers ? t('finance.setup.categories.holdsOthers') : t('finance.setup.categories.parentHelp')" hint>
        <SelectInput v-model="parentValue" :disabled="holdsOthers" data-testid="finance-category-parent">
          <option :value="null">{{ t('finance.setup.categories.noParent') }}</option>
          <option v-for="parent in parents" :key="parent.id" :value="parent.id">
            {{ parent.archived ? t('finance.setup.categories.archivedParent', {name: parent.name}) : parent.name }}
          </option>
        </SelectInput>
      </LabelledField>
      <ToggleSetting v-if="takesIncome" v-model="donation" :label="t('finance.setup.categories.donation')"
                     :hint="t('finance.setup.categories.donationHint')" data-testid="finance-category-donation"/>
      <LabelledField v-if="takesIncome && donation" help-as-hint :label="t('finance.setup.categories.receiptKind')"
                     :help="t('finance.setup.categories.receiptKindHelp')">
        <ToggleSwitch v-model="receiptKind" :option-a="ReceiptKind.DONATION" :option-b="ReceiptKind.MEMBERSHIP_FEE"
                      :label-a="t('finance.setup.categories.receiptKinds.DONATION')"
                      :label-b="t('finance.setup.categories.receiptKinds.MEMBERSHIP_FEE')" data-testid="finance-category-receipt-kind"/>
      </LabelledField>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="saving || !name.trim()" :icon="category ? ['fas', 'floppy-disk'] : ['fas', 'plus']"
                       data-testid="finance-category-submit" @click="submit">
          {{ category ? t('common.save') : t('finance.setup.categories.create') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
