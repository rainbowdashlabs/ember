/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import {FinanceCsvPreset, type FinanceCsvMapping} from '@/api/generated/schema'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import FileUploadField from '@/components/input/FileUploadField.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {csvHeadings, decodeStatement, isCamt, REQUIRED_MAPPING_FIELDS} from '@/components/finance/statements'
import {useAsyncAction} from '@/composables/useAsyncAction'
import StatementColumns from './StatementColumns.vue'
import HintIcon from '@/components/typography/HintIcon.vue'

/**
 * Reads a bank statement file for an account and opens its review. A CAMT.053 file needs nothing more. A CSV
 * file is read by the layout of its bank, which is recognised by itself, or by the columns picked from its
 * headings; what was picked last for the account comes preselected. Nothing is booked before the review is
 * confirmed.
 */
const open = defineModel<boolean>({required: true})

const props = withDefaults(defineProps<{
  accountId: number
  /** Where the finances come from, the station's own where left out. */
  source?: FinanceSource
}>(), {source: () => localFinanceSource()})

const {t} = useI18n()
const router = useRouter()
const AUTOMATIC = 'AUTOMATIC'
const COLUMNS = 'COLUMNS'
const PRESETS = Object.values(FinanceCsvPreset)
const MAX_BYTES = 5 * 1024 * 1024

const file = ref<File | null>(null)
const camt = ref(false)
const headings = ref<string[]>([])
const layout = ref<string>(AUTOMATIC)
const mapping = ref<FinanceCsvMapping>({})

const layoutValue = computed({
  get: () => layout.value,
  set: (value: string | number | null | undefined) => { layout.value = typeof value === 'string' ? value : AUTOMATIC },
})
const mappingReady = computed(() => REQUIRED_MAPPING_FIELDS.every(field => (mapping.value[field] ?? '') !== ''))
const ready = computed(() => file.value !== null && (camt.value || layout.value !== COLUMNS || mappingReady.value))

async function pick(picked: File) {
  file.value = picked
  const text = decodeStatement(await picked.arrayBuffer())
  camt.value = isCamt(text)
  const found = camt.value ? null : csvHeadings(text)
  headings.value = found?.headings ?? []
  if (found && layout.value === COLUMNS) mapping.value = {...mapping.value, delimiter: found.delimiter}
}

const {running, failure, run: submit, clearError} = useAsyncAction(async () => {
  if (!file.value) return
  const preset = PRESETS.find(candidate => candidate === layout.value) ?? null
  const view = await props.source.uploadStatement(props.accountId, file.value, {
    preset: camt.value ? null : preset,
    mapping: !camt.value && layout.value === COLUMNS ? mapping.value : null,
    detect: !camt.value && layout.value === AUTOMATIC,
  })
  open.value = false
  await router.push(props.source.statementHref(view.statement.id))
})

watch(open, async isOpen => {
  if (!isOpen) return
  clearError()
  file.value = null
  camt.value = false
  headings.value = []
  const kept = await props.source.statementFormat(props.accountId).catch(() => null)
  layout.value = kept?.mapping ? COLUMNS : kept?.preset ?? AUTOMATIC
  mapping.value = kept?.mapping ?? {}
}, {immediate: true})
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4" data-testid="finance-statement-upload">
      <div class="flex items-center gap-1">
        <SubHeader>{{ t('finance.statements.uploadTitle') }}</SubHeader>
        <HintIcon :text="t('finance.statements.uploadHint')"/>
      </div>
      <FileUploadField :max-size="MAX_BYTES" accept=".xml,.csv,.txt,text/csv,application/xml,text/xml"
                       :label="t('finance.statements.uploadPick')" :disabled="running" droppable @select="pick"/>
      <MutedText v-if="file" tag="p" size="sm" data-testid="finance-statement-file">
        {{ camt ? t('finance.statements.camtFile', {name: file.name}) : t('finance.statements.csvFile', {name: file.name}) }}
      </MutedText>
      <template v-if="file && !camt">
        <LabelledField :label="t('finance.statements.layout')">
          <SelectInput v-model="layoutValue" data-testid="finance-statement-layout">
            <option :value="AUTOMATIC">{{ t('finance.statements.layoutAutomatic') }}</option>
            <option v-for="preset in PRESETS" :key="preset" :value="preset">{{ t(`finance.statements.preset.${preset}`) }}</option>
            <option :value="COLUMNS">{{ t('finance.statements.layoutColumns') }}</option>
          </SelectInput>
        </LabelledField>
        <StatementColumns v-if="layout === COLUMNS" v-model="mapping" :headings="headings"/>
      </template>
      <FailureAlert :failure="failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="running || !ready" :icon="['fas', 'file-import']" data-testid="finance-statement-upload-submit" @click="submit">
          {{ t('finance.statements.read') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
