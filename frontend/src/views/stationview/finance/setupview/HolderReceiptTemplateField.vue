/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import type {FinanceTemplateChoice} from '@/api/generated/schema'
import {listHolderReceiptTemplates} from '@/api/finance'

/**
 * Picks the collective receipt template a holder's members draw their own donation receipts from, among the
 * station's templates of that kind in use. A holder that has one keeps it unless another is picked; where its
 * template is no longer in use, for one archived, it still shows as the current one. One without a template offers
 * the starter template instead, which the station gets once the holder may confirm donations.
 */
const templateId = defineModel<number | null>({required: true})

const props = defineProps<{
  /** The template the holder uses now, or nothing for a new holder or one without. */
  current: number | null
}>()

const {t} = useI18n()
const choices = ref<FinanceTemplateChoice[]>([])
const loaded = ref(false)

onMounted(async () => {
  try {
    choices.value = await listHolderReceiptTemplates()
    loaded.value = true
  } catch {
    choices.value = []
  }
})

const currentGone = computed(
  () => loaded.value && props.current !== null && !choices.value.some(choice => choice.id === props.current),
)

const value = computed({
  get: () => templateId.value,
  set: (picked: string | number | null | undefined) => {
    templateId.value = picked === null || picked === undefined || picked === '' ? null : Number(picked)
  },
})
</script>

<template>
  <LabelledField help-as-hint :label="t('finance.setup.holders.receiptTemplate')" :help="t('finance.setup.holders.receiptTemplateHelp')">
    <SelectInput v-model="value" class="w-full" data-testid="finance-holder-receipt-template">
      <option v-if="props.current === null" :value="null">{{ t('finance.setup.holders.starterTemplate') }}</option>
      <option v-else-if="currentGone" :value="props.current" data-testid="finance-holder-receipt-template-gone">{{ t('finance.setup.holders.currentTemplateGone') }}</option>
      <option v-for="choice in choices" :key="choice.id" :value="choice.id">{{ choice.name }}</option>
    </SelectInput>
  </LabelledField>
</template>
