/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import Alert from '@/components/feedback/Alert.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import RadioInput from '@/components/input/toggle/RadioInput.vue'
import {StationModule, StationPermission, TemplateFinanceKind, type FinanceTemplateInUse} from '@/api/generated/schema'
import {usePermissions} from '@/composables/usePermissions'
import {templateSigns, type TemplateDraft} from './templateDraft'

/**
 * What a station's template is for: documents for members, or one of the three finance documents. Only whoever sets
 * up the finances chooses it; everybody else sees it as it is, and only where the template draws a finance document.
 *
 * <p>A station keeps one template in use per finance kind, so a kind another template holds is shown as taken, with
 * that template's name and a link to it. A finance document is about no member and is never signed, so choosing a
 * finance kind switches self service and appointments off and drops the signing settings. Signature lines or fields
 * the template still carries are pointed out right away, since saving refuses them.
 */
const draft = defineModel<TemplateDraft>({required: true})

const props = defineProps<{
  /** The finance templates in use other than this one. */
  taken: readonly FinanceTemplateInUse[]
  /** The route of the editor, to lead to a template holding a kind. */
  editRoute: string
}>()

const {t} = useI18n()
const {hasPermission, isModuleEnabled} = usePermissions()

const KINDS = [
  {kind: TemplateFinanceKind.NONE, icon: ['fas', 'file-lines']},
  {kind: TemplateFinanceKind.INVOICE, icon: ['fas', 'file-invoice-dollar']},
  {kind: TemplateFinanceKind.DONATION_RECEIPT, icon: ['fas', 'receipt']},
  {kind: TemplateFinanceKind.COLLECTIVE_RECEIPT, icon: ['fas', 'layer-group']},
] as const

const chooses = computed(() => isModuleEnabled(StationModule.FINANCE) && hasPermission(StationPermission.FINANCE_MANAGER))
const shown = computed(() => chooses.value || draft.value.financeKind !== TemplateFinanceKind.NONE)
const choices = computed(() => KINDS.map(choice => ({
  ...choice,
  holder: props.taken.find(entry => entry.kind === choice.kind) ?? null,
})))
const signsAsFinance = computed(() => draft.value.financeKind !== TemplateFinanceKind.NONE && templateSigns(draft.value))

const selected = computed({
  get: () => draft.value.financeKind,
  set: (value: string | undefined) => {
    const kind = KINDS.find(choice => choice.kind === value)?.kind ?? TemplateFinanceKind.NONE
    draft.value.financeKind = kind
    if (kind === TemplateFinanceKind.NONE) return
    draft.value.selfService = false
    draft.value.forAppointments = false
    draft.value.signing = null
  },
})
</script>

<template>
  <div v-if="shown" class="space-y-2" data-testid="template-finance">
    <FieldLabel>{{ t('documentTemplates.financeKind') }}</FieldLabel>
    <div class="grid gap-2 sm:grid-cols-2 lg:grid-cols-4" role="radiogroup" :aria-label="t('documentTemplates.financeKind')">
      <div v-for="choice in choices" :key="choice.kind"
           class="space-y-1 rounded-theme border p-3"
           :class="selected === choice.kind ? 'border-primary bg-primary/10' : 'border-bg-light-accent dark:border-bg-dark-accent'"
           :data-testid="`template-finance-kind-${choice.kind}`">
        <label class="flex cursor-pointer items-center gap-2" :class="{'cursor-not-allowed opacity-60': !chooses || choice.holder}">
          <RadioInput v-model="selected" :value="choice.kind" :disabled="!chooses || choice.holder !== null"
                      :data-testid="`template-finance-kind-input-${choice.kind}`"/>
          <AppIcon :icon="[...choice.icon]" aria-hidden="true" class="text-(--text-muted)"/>
          <span class="text-sm font-medium">{{ t(`documentTemplates.financeKindName.${choice.kind}`) }}</span>
        </label>
        <MutedText v-if="choice.holder" tag="p" size="xs" :data-testid="`template-finance-kind-taken-${choice.kind}`">
          {{ t('documentTemplates.financeKindTaken') }}
          <NuxtLink :to="{name: editRoute, params: {id: choice.holder.templateId}}" class="text-(--link) hover:underline">{{ choice.holder.name }}</NuxtLink>
        </MutedText>
      </div>
    </div>
    <MutedText tag="p" size="sm">{{ t('documentTemplates.financeKindHelp') }}</MutedText>
    <Alert v-if="signsAsFinance" variant="error" data-testid="template-finance-signs">{{ t('documentTemplates.financeKindSigns') }}</Alert>
  </div>
</template>
