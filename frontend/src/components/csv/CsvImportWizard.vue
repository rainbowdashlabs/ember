/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, useSlots} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FileUploadButton from '@/components/button/FileUploadButton.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import SheetSelect from './SheetSelect.vue'
import {SPREADSHEET_ACCEPT} from '@/util/tableFile'
import {CsvImportSteps, type CsvImportController} from '@/composables/useCsvImport'

const props = defineProps<{
  importer: CsvImportController
  accept?: string
  /** Whether the preview still waits for a decision, in which case the import cannot be started from it. */
  commitBlocked?: boolean
}>()

const {t} = useI18n()
const slots = useSlots()

const importer = props.importer
const {step, loading, failure, separator, fileName, lineCount, hasFile, spreadsheet, sheetNames, sheetName} = importer

const separatorChoices = computed(() => [
  {label: ';', value: ';'},
  {label: ',', value: ','},
  {label: t('csvImport.tab'), value: '\t'},
])

const hasPreviewStep = computed(() => !!slots.preview)

const accepted = computed(() => `${props.accept ?? '.csv,.tsv,.txt'},${SPREADSHEET_ACCEPT}`)

function advanceFromMapping() {
  if (hasPreviewStep.value) importer.showPreview()
  else importer.commit()
}
</script>

<template>
  <div class="space-y-6">
    <FailureAlert :failure="failure"/>

    <NeutralContainer v-if="step === CsvImportSteps.UPLOAD" class="space-y-4">
      <SubHeader>{{ t('csvImport.uploadTitle') }}</SubHeader>
      <div class="flex items-center gap-4 flex-wrap">
        <FileUploadButton :accept="accepted" @select="importer.selectFile">
          {{ t('csvImport.chooseFile') }}
        </FileUploadButton>
        <span v-if="fileName && hasFile" class="text-sm">
          <font-awesome-icon :icon="['fas', 'check']" class="text-success mr-1"/>
          {{ fileName }} ({{ lineCount }} {{ t('csvImport.rows') }})
        </span>
      </div>
      <div class="flex items-center gap-6 flex-wrap">
        <SheetSelect v-if="spreadsheet" v-model="sheetName" :sheets="sheetNames"/>
        <div v-else class="flex items-center gap-2">
          <FieldLabel hint>{{ t('csvImport.separator') }}</FieldLabel>
          <SelectInput v-model="separator" class="w-24">
            <option v-for="option in separatorChoices" :key="option.label" :value="option.value">{{ option.label }}</option>
          </SelectInput>
        </div>
        <slot name="uploadOptions"/>
      </div>
      <PrimaryButton :disabled="!hasFile || loading" @click="importer.parse()">
        {{ loading ? t('common.loading') : t('csvImport.next') }}
      </PrimaryButton>
    </NeutralContainer>

    <template v-else-if="step === CsvImportSteps.MAPPING">
      <slot name="mapping"/>
      <ButtonRow pair align="between">
        <SecondaryButton @click="importer.goBack()">{{ t('common.back') }}</SecondaryButton>
        <PrimaryButton
            :disabled="loading"
            :icon="['fas', hasPreviewStep ? 'eye' : 'file-import']"
            @click="advanceFromMapping"
        >
          {{ loading ? t('common.loading') : hasPreviewStep ? t('csvImport.preview') : t('csvImport.import') }}
        </PrimaryButton>
      </ButtonRow>
    </template>

    <template v-else-if="step === CsvImportSteps.PREVIEW">
      <slot name="preview"/>
      <ButtonRow pair align="between">
        <SecondaryButton @click="importer.goBack()">{{ t('common.back') }}</SecondaryButton>
        <PrimaryButton
            :disabled="loading || commitBlocked"
            :icon="['fas', 'file-import']"
            data-testid="commit-import"
            @click="importer.commit()"
        >
          {{ loading ? t('common.loading') : t('csvImport.import') }}
        </PrimaryButton>
      </ButtonRow>
    </template>

    <slot v-else name="done"/>

    <Spinner v-if="loading" size="lg"/>
  </div>
</template>
