/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import {StationModule, type FinanceDuesPlan, type SourceOccurrenceResponse} from '@/api/generated/schema'
import {listEventFees} from '@/api/finance'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {usePermissions} from '@/composables/usePermissions'

/**
 * The payment request a checklist column follows, chosen among the fees of the appointment date the checklist
 * follows. Shown only while finances run and such a fee exists, or the column already follows one.
 */
const duesPlanId = defineModel<number | null>({required: true})

const props = defineProps<{
  source: SourceOccurrenceResponse
}>()

const {t} = useI18n()
const {isModuleEnabled} = usePermissions()
const fees = ref<FinanceDuesPlan[]>([])
const runsFinances = computed(() => isModuleEnabled(StationModule.FINANCE))

useAsyncLoader(async () => {
  fees.value = runsFinances.value ? await listEventFees(props.source.eventId, props.source.eventDate).catch(() => []) : []
})

const feeValue = computed({
  get: () => duesPlanId.value,
  set: (value: string | number | null | undefined) => { duesPlanId.value = value === null || value === undefined || value === '' ? null : Number(value) },
})
</script>

<template>
  <div v-if="runsFinances && (fees.length > 0 || duesPlanId !== null)">
    <FieldLabel>{{ t('checklist.columnFee') }}</FieldLabel>
    <SelectInput v-model="feeValue" data-testid="checklist-column-fee">
      <option :value="null">{{ t('checklist.columnFeeNone') }}</option>
      <option v-if="duesPlanId !== null && !fees.some(fee => fee.id === duesPlanId)" :value="duesPlanId">{{ t('checklist.columnFeeOther') }}</option>
      <option v-for="fee in fees" :key="fee.id" :value="fee.id">{{ fee.name }}</option>
    </SelectInput>
    <p class="text-xs text-(--text-muted)">{{ t('checklist.columnFeeHint') }}</p>
  </div>
</template>
