/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import CsvImportWizard from '@/components/csv/CsvImportWizard.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import { describeFailure, type Failure } from '@/util/failure'
import UpdateImportHeader from './updateimportview/UpdateImportHeader.vue'
import UpdateDoneStep from './updateimportview/UpdateDoneStep.vue'
import MappingStep from './importshared/MappingStep.vue'
import MemberImportPreview from './importshared/MemberImportPreview.vue'
import { useMemberCsvImport } from './importshared/useMemberCsvImport'
import { valueImportFields, type UpdateFields } from './importshared/memberImport'
import type { UpdateImportResult } from '@/api/generated/schema'

/**
 * Reads values from a list into members the station already has, matched by name: for the member management, and
 * for caretakers into the fields their groups look after. Nobody is created.
 */
const { t } = useI18n()

const writable = ref<UpdateFields | null>(null)
const loadFailure = ref<Failure | null>(null)

const flow = useMemberCsvImport<UpdateImportResult>({
  previewPath: '/members/import-update/preview',
  importPath: '/members/import-update',
  defaultScope: 'MEMBER',
  primaryGroup: () => t('valueImport.groupMember'),
  values: writable,
})
const { importer, targetOptions, fieldScopeGroups, needsValueMap, valuesForTarget, dateFormat, waiting } = flow
const { mapping, headers, rows, preview, result } = importer

onMounted(async () => {
  try {
    writable.value = await valueImportFields()
  } catch (error) {
    loadFailure.value = describeFailure(error, t)
  }
})
</script>

<template>
  <ViewContent :title="t('pages.members-import-update.title')" :subtitle="t('pages.members-import-update.subtitle')">
    <div class="space-y-6">
      <UpdateImportHeader/>
      <FailureAlert :failure="loadFailure"/>
      <Alert v-if="writable && !writable.editsMembers && !writable.fieldIds.length" variant="info" data-testid="nothing-writable">
        {{ t('valueImport.nothingWritable') }}
      </Alert>

      <CsvImportWizard v-else-if="writable" :importer="importer" accept=".csv,.txt" :commit-blocked="waiting.length > 0">
        <template #mapping>
          <MappingStep
              v-model:mappings="mapping"
              v-model:date-format="dateFormat"
              :headers="headers"
              :rows="rows"
              :target-options="targetOptions"
              :field-scope-groups="fieldScopeGroups"
              :primary-group-label="t('valueImport.groupMember')"
              :manager-count="0"
              :needs-value-map-fn="needsValueMap"
              :values-for-target="valuesForTarget"
          />
        </template>

        <template #preview>
          <MemberImportPreview
              :flow="flow"
              :title="t('valueImport.previewTitle', { count: preview?.members.length ?? 0 })"
              :creates-accounts="false"
          />
        </template>

        <template #done>
          <UpdateDoneStep v-if="result" :result="result" @start-over="importer.reset()"/>
        </template>
      </CsvImportWizard>
    </div>
  </ViewContent>
</template>
