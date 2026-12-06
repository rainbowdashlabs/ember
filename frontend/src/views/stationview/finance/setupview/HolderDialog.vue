/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import FormDialog from '@/components/feedback/FormDialog.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import DateInput from '@/components/input/datetime/DateInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import {ExemptionKind, type FinanceHolder} from '@/api/generated/schema'
import {createHolder, updateHolder} from '@/api/finance'
import {useDialogForm} from '@/composables/useDialogForm'
import {coversPeriod, holderDraft, holderRequest, yearOf, type HolderFormDraft} from './holderDraft'
import SelectInput from '@/components/input/select/SelectInput.vue'
import HintIcon from '@/components/typography/HintIcon.vue'
import HolderReceiptTemplateField from './HolderReceiptTemplateField.vue'

/**
 * Adds a holder, or changes one: its name and address, the tax details its donation receipts and invoices will
 * print, and the template members draw their own donation receipts from. Only the name is needed; the tax details
 * can wait until the first receipt.
 */
const open = defineModel<boolean>({required: true})

const props = defineProps<{
  /** The holder to change, or nothing to add a new one. */
  holder?: FinanceHolder | null
  onSaved: () => Promise<void> | void
}>()

const {t} = useI18n()
const draft = ref<HolderFormDraft>(holderDraft())
const KINDS: readonly ExemptionKind[] = [ExemptionKind.EXEMPTION_NOTICE, ExemptionKind.TAX_ASSESSMENT_ANNEX, ExemptionKind.SEPARATE_FINDING_60A]
const kindValue = computed({
  get: () => draft.value.exemptionKind,
  set: (value: string | null | undefined) => { draft.value.exemptionKind = value ? value as ExemptionKind : null },
})
const kindMissing = computed(() => draft.value.exemptionNoticeDate.trim() !== '' && draft.value.exemptionKind === null)

const {running: saving, failure, run: submit} = useDialogForm(open, () => {
  draft.value = holderDraft(props.holder)
}, async () => {
  const request = holderRequest(draft.value, props.holder)
  if (props.holder) await updateHolder(props.holder.id, request)
  else await createHolder(request)
}, () => props.onSaved())
</script>

<template>
  <FormDialog v-model="open" size="lg" :title="holder ? t('finance.setup.holders.edit') : t('finance.setup.holders.create')"
              :submit-icon="holder ? ['fas', 'floppy-disk'] : ['fas', 'plus']" :submit-label="holder ? t('common.save') : t('finance.setup.holders.create')"
              :failure="failure" :running="saving" :disabled="!draft.name.trim() || kindMissing" submit-testid="finance-holder-submit" @submit="submit">
    <LabelledField :label="t('finance.holder.name')">
      <TextInput v-model="draft.name" maxlength="200" data-testid="finance-holder-name"/>
    </LabelledField>
    <LabelledField :label="t('finance.holder.address')" hint>
      <TextAreaInput v-model="draft.address" :rows="3" data-testid="finance-holder-address"/>
    </LabelledField>
    <div class="flex items-center gap-1">
      <SubHeader>{{ t('finance.setup.holders.taxTitle') }}</SubHeader>
      <HintIcon :text="t('finance.setup.holders.taxHint')"/>
    </div>
    <div class="grid gap-4 sm:grid-cols-2">
      <LabelledField :label="t('finance.holder.taxNumber')" hint>
        <TextInput v-model="draft.taxNumber" data-testid="finance-holder-tax-number"/>
      </LabelledField>
      <LabelledField :label="t('finance.holder.taxOffice')" hint>
        <TextInput v-model="draft.taxOffice"/>
      </LabelledField>
      <LabelledField :label="t('finance.holder.exemptionKind')" hint>
        <SelectInput v-model="kindValue" data-testid="finance-holder-exemption-kind">
          <option :value="null">{{ t('finance.setup.holders.noKind') }}</option>
          <option v-for="kind in KINDS" :key="kind" :value="kind">{{ t(`finance.setup.holders.kind.${kind}`) }}</option>
        </SelectInput>
      </LabelledField>
      <LabelledField :label="t('finance.holder.exemptionNoticeDate')" hint>
        <DateInput v-model="draft.exemptionNoticeDate"/>
      </LabelledField>
      <LabelledField v-if="coversPeriod(draft.exemptionKind)" help-as-hint :label="t('finance.holder.exemptionPeriod')" :help="t('finance.setup.holders.exemptionPeriodHelp')" hint>
        <div class="flex items-center gap-2">
          <NumberInput :model-value="draft.exemptionPeriodFrom ?? undefined" :placeholder="t('finance.setup.holders.periodFrom')"
                       data-testid="finance-holder-period-from" @update:model-value="draft.exemptionPeriodFrom = yearOf($event)"/>
          <span>{{ t('finance.setup.holders.periodTo') }}</span>
          <NumberInput :model-value="draft.exemptionPeriodTo ?? undefined" :placeholder="t('finance.setup.holders.periodTo')"
                       data-testid="finance-holder-period-to" @update:model-value="draft.exemptionPeriodTo = yearOf($event)"/>
        </div>
      </LabelledField>
      <LabelledField help-as-hint :label="t('finance.holder.signatory')" :help="t('finance.setup.holders.signatoryHelp')" hint>
        <TextInput v-model="draft.signatory"/>
      </LabelledField>
    </div>
    <LabelledField help-as-hint :label="t('finance.holder.exemptPurposes')" :help="t('finance.setup.holders.exemptPurposesHelp')" hint>
      <TextAreaInput v-model="draft.exemptPurposes" :rows="2"/>
    </LabelledField>
    <LabelledField help-as-hint :label="t('finance.holder.vatNote')" :help="t('finance.setup.holders.vatNoteHelp')" hint>
      <TextAreaInput v-model="draft.vatNote" :rows="2"/>
    </LabelledField>
    <HolderReceiptTemplateField v-model="draft.receiptTemplateId" :current="holder?.receiptTemplateId ?? null"/>
  </FormDialog>
</template>
