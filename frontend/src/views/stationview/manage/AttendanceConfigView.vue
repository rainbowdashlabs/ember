/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import EditButton from '@/components/button/EditButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import type {AttendanceTemplate} from '@/api/generated/schema'
import {attendance} from '@/api'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {describeFailure, saying} from '@/util/failure'
import {useConfigPanel} from '@/composables/useConfigPanel'
import {draftOf as ruleDraftOf, inputOf, savable} from '@/components/attendance/timerules/timeRuleDraft'
import {draftOf as fieldDraftOf, requestOf} from './attendanceconfigedit/attendanceFieldDraft'
import {createTemplateWithParts} from './attendanceconfigedit/createTemplate'

const {t} = useI18n()
const router = useRouter()

const {config: templates, loading, failure, reload: loadTemplates} = useConfigPanel<AttendanceTemplate[]>({
  initial: [],
  fetch: () => attendance.listTemplates(),
})
const {
  show: showDeleteModal,
  target: deleteTarget,
  requestDelete,
  confirm: confirmDelete,
} = useConfirmDelete<AttendanceTemplate>({
  onDelete: tpl => attendance.deleteTemplate(tpl.id),
  onSuccess: () => loadTemplates(),
  failure,
})

function navigateToCreate() {
  router.push({name: 'station-attendance-config-edit'})
}

function openWizard() {
  router.push({name: 'station-attendance-config-wizard'})
}

function navigateToEdit(id: number) {
  router.push({name: 'station-attendance-config-edit', params: {id}})
}

/**
 * Copies a template with its member types, groups, fields and time rules, then fetches the list again.
 *
 * <p>A time rule whose group or tag is gone names nobody any more and is left out, since it could not be
 * saved on the copy either.
 *
 * <p>The refresh is answered for separately: a copy that was made and a list that then failed to
 * come back used to read as a refused copy, and the reader duplicates the template twice. A copy whose
 * parts did not all arrive shows that, so it is completed rather than copied again.
 */
async function duplicateTemplate(tpl: AttendanceTemplate) {
  failure.value = null
  try {
    const [detail, rules] = await Promise.all([attendance.getTemplate(tpl.id), attendance.listTemplateTimeRules(tpl.id)])
    const copy = await createTemplateWithParts({
      name: (detail.name ?? '') + ' (Kopie)',
      userTypes: detail.userTypes ?? [],
      groups: detail.groups ?? [],
      fields: (detail.fields ?? []).map((field, position) => requestOf(fieldDraftOf(field), position)),
      timeRules: rules.map(ruleDraftOf).filter(rule => savable([rule])).map(inputOf),
    })
    if (copy.failedPart) failure.value = saying(describeFailure(copy.error, t), t('attendanceConfig.copiedPartly'))
  } catch (e) {
    failure.value = describeFailure(e, t)
    return
  }
  const partly = failure.value
  await loadTemplates()
  const stale = failure.value
  if (partly) failure.value = partly
  else if (stale) failure.value = saying(stale, t('failure.staleAfterAction'))
}
</script>

<template>
  <ViewContent
      :title="t('pages.station-attendance-config.title')"
      :subtitle="t('pages.station-attendance-config.subtitle')"
  >
    <div class="space-y-6">
      <ButtonRow>
        <PrimaryButton :icon="['fas', 'plus']" @click="navigateToCreate">
          {{ t('attendanceConfig.create') }}
        </PrimaryButton>
        <SecondaryButton :icon="['fas', 'wand-magic-sparkles']" data-testid="attendance-template-wizard" @click="openWizard">
          {{ t('attendanceConfig.wizard.open') }}
        </SecondaryButton>
      </ButtonRow>

      <Spinner v-if="loading" size="lg"/>

      <FailureAlert :failure="failure"/>

      <EmptyState v-if="!loading && templates.length === 0 && !failure">
        <div class="space-y-3">
          <p>{{ t('attendanceConfig.empty') }}</p>
          <p class="text-sm">{{ t('attendanceConfig.wizard.emptyHint') }}</p>
          <PrimaryButton :icon="['fas', 'wand-magic-sparkles']" data-testid="empty-attendance-template-wizard" @click="openWizard">
            {{ t('attendanceConfig.wizard.open') }}
          </PrimaryButton>
        </div>
      </EmptyState>

      <div v-if="!loading" class="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <NeutralContainer v-for="tpl in templates" :key="tpl.id" class="flex items-center justify-between">
          <span class="font-medium">{{ tpl.name }}</span>
          <div class="flex items-center gap-2">
            <IconButton :icon="['fas', 'copy']" :label="t('attendanceConfig.duplicate')"
                        class="text-secondary hover:bg-secondary/15" @click="duplicateTemplate(tpl)"/>
            <EditButton @click="navigateToEdit(tpl.id)"/>
            <DeleteButton @click="requestDelete(tpl)"/>
          </div>
        </NeutralContainer>
      </div>

      <ConfirmDeleteModal
          v-model="showDeleteModal"
          :message="t('attendanceConfig.deleteConfirm', {name: deleteTarget?.name})"
          @confirm="confirmDelete"
      />
    </div>
  </ViewContent>
</template>
