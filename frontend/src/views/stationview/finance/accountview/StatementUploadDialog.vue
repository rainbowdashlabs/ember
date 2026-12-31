/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import {localFinanceSource, type FinanceSource} from '@/components/finance/financeSource'
import {FinanceCsvPreset, type FinanceCsvMapping} from '@/api/generated/schema'
import FormDialog from '@/components/feedback/FormDialog.vue'
import FileUploadField from '@/components/input/FileUploadField.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {csvHeadings, isCamt, REQUIRED_MAPPING_FIELDS} from '@/components/finance/statements'
import {useTableFile} from '@/composables/useTableFile'
import {isSpreadsheet, MAX_SPREADSHEET_BYTES, sheetAsFile, SPREADSHEET_ACCEPT} from '@/util/tableFile'
import SheetSelect from '@/components/csv/SheetSelect.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import {describeFailure, FailureKind, type Failure} from '@/util/failure'
import {useDialogForm} from '@/composables/useDialogForm'
import StatementColumns from './StatementColumns.vue'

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
const maxBytes = Math.max(MAX_BYTES, MAX_SPREADSHEET_BYTES)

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

const table = useTableFile()
const {sheetName, sheetNames, spreadsheet} = table
const readFailure = ref<Failure | null>(null)
const reading = ref(false)
const shownFailure = computed(() => readFailure.value ?? failure.value)

/**
 * Reads a picked file. A spreadsheet goes to the server once and is uploaded as the chosen sheet in
 * CSV, which the statement is then read from like any CSV file.
 */
async function pick(picked: File) {
  file.value = null
  readFailure.value = null
  if (!isSpreadsheet(picked.name) && picked.size > MAX_BYTES) {
    readFailure.value = {
      kind: FailureKind.REJECTED,
      message: t('csvImport.fileTooLarge', {size: MAX_BYTES / (1024 * 1024)}),
      guidance: t('failure.REJECTED.guidance'),
      reportable: false,
    }
    return
  }
  reading.value = true
  try {
    await table.load(picked)
  } catch (thrown) {
    readFailure.value = describeFailure(thrown, t)
    return
  } finally {
    reading.value = false
  }
  file.value = picked
  readSheet()
}

table.onSheetChange(readSheet)

function readSheet() {
  const text = table.csv.value
  camt.value = !spreadsheet.value && isCamt(text)
  const found = camt.value ? null : csvHeadings(text)
  headings.value = found?.headings ?? []
  if (found && layout.value === COLUMNS) mapping.value = {...mapping.value, delimiter: found.delimiter}
}

/** The file the statement is read from: the picked one, or the chosen sheet of a spreadsheet as CSV. */
function uploaded(picked: File): File {
  return spreadsheet.value ? sheetAsFile(picked, table.csv.value) : picked
}

const {running, failure, run: submit} = useDialogForm(open, reset, async () => {
  if (!file.value) return false
  const preset = PRESETS.find(candidate => candidate === layout.value) ?? null
  const view = await props.source.uploadStatement(props.accountId, uploaded(file.value), {
    preset: camt.value ? null : preset,
    mapping: !camt.value && layout.value === COLUMNS ? mapping.value : null,
    detect: !camt.value && layout.value === AUTOMATIC,
  })
  return view
}, view => router.push(props.source.statementHref(view.statement.id)))

/** Starts without a file, on the layout the account reads its statements by. */
async function reset() {
  file.value = null
  readFailure.value = null
  table.clear()
  camt.value = false
  headings.value = []
  const kept = await props.source.statementFormat(props.accountId).catch(() => null)
  layout.value = kept?.mapping ? COLUMNS : kept?.preset ?? AUTOMATIC
  mapping.value = kept?.mapping ?? {}
}
</script>

<template>
  <FormDialog v-model="open" size="lg" :title="t('finance.statements.uploadTitle')" :hint="t('finance.statements.uploadHint')"
              :failure="shownFailure" :running="running" :disabled="!ready" :submit-icon="['fas', 'file-import']"
              :submit-label="t('finance.statements.read')" submit-testid="finance-statement-upload-submit" @submit="submit">
    <FileUploadField :max-size="maxBytes" :accept="`.xml,.csv,.txt,text/csv,application/xml,text/xml,${SPREADSHEET_ACCEPT}`"
                     :label="t('finance.statements.uploadPick')" :disabled="running || reading" droppable @select="pick"/>
    <Spinner v-if="reading"/>
    <MutedText v-if="file" tag="p" size="sm" data-testid="finance-statement-file">
      {{ camt ? t('finance.statements.camtFile', {name: file.name}) : t('finance.statements.csvFile', {name: file.name}) }}
    </MutedText>
    <SheetSelect v-if="file && spreadsheet" v-model="sheetName" :sheets="sheetNames"/>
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
  </FormDialog>
</template>
