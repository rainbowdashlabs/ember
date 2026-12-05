/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {StationModule, StationPermission, TemplateFinanceKind} from '@/api/generated/schema'
import {usePermissions} from '@/composables/usePermissions'
import type {TemplateDraft} from './templateDraft'

/**
 * Whether a station's template draws invoices or donation receipts for the finances. Only whoever sets up the
 * finances chooses it; everybody else sees it as it is. Such a template draws documents about no member, so it
 * is never offered for self service or appointments, and choosing a kind switches both off.
 */
const draft = defineModel<TemplateDraft>({required: true})

const {t} = useI18n()
const {hasPermission, isModuleEnabled} = usePermissions()

const KINDS: readonly TemplateFinanceKind[] = [
  TemplateFinanceKind.NONE, TemplateFinanceKind.INVOICE, TemplateFinanceKind.DONATION_RECEIPT, TemplateFinanceKind.COLLECTIVE_RECEIPT,
]

const chooses = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))
const shown = computed(() => chooses.value || draft.value.financeKind !== TemplateFinanceKind.NONE)

function setKind(value: string | number | null | undefined) {
  const kind = KINDS.find(candidate => candidate === value) ?? TemplateFinanceKind.NONE
  draft.value.financeKind = kind
  if (kind !== TemplateFinanceKind.NONE) {
    draft.value.selfService = false
    draft.value.forAppointments = false
  }
}
</script>

<template>
  <NeutralContainer v-if="shown" class="space-y-4" data-testid="template-finance">
    <SubHeader>{{ t('documentTemplates.financeTitle') }}</SubHeader>
    <LabelledField :label="t('documentTemplates.financeKind')" :help="t('documentTemplates.financeKindHelp')">
      <SelectInput :model-value="draft.financeKind" :disabled="!chooses" data-testid="template-finance-kind" @update:model-value="setKind">
        <option v-for="kind in KINDS" :key="kind" :value="kind">{{ t(`documentTemplates.financeKindName.${kind}`) }}</option>
      </SelectInput>
    </LabelledField>
  </NeutralContainer>
</template>
