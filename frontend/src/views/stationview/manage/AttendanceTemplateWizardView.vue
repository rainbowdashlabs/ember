/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import TimeRulesSummary from '@/components/attendance/timerules/TimeRulesSummary.vue'
import {loadTimeRuleChoices, type TimeRuleChoices} from '@/components/attendance/timerules/timeRuleChoices'
import CreationWizardFrame from '@/components/wizard/CreationWizardFrame.vue'
import PartlyCreatedNotice from '@/components/wizard/PartlyCreatedNotice.vue'
import WizardSummary, {type WizardSummaryRow} from '@/components/wizard/WizardSummary.vue'
import {justCreatedLocation} from '@/components/wizard/useJustCreated'
import {useWizard} from '@/components/wizard/useWizard'
import {memberGroups} from '@/api'
import type {MemberGroup} from '@/api/generated/schema'
import {StationUserTypeLabels} from '@/api/types'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useStations} from '@/composables/useStations'
import {describeFailure, saying, type Failure} from '@/util/failure'
import TemplateNameField from './attendanceconfigedit/TemplateNameField.vue'
import FieldsList from './attendanceconfigedit/FieldsList.vue'
import WhoStep from './attendancetemplatewizard/WhoStep.vue'
import TemplateTimeRulesFields from './attendanceconfigedit/TemplateTimeRulesFields.vue'
import {templateGroupName} from './attendanceconfigedit/templateGroups'
import {createTemplateWithParts} from './attendanceconfigedit/createTemplate'
import {
  AttendanceWizardSteps,
  attendanceWizardSteps,
  initialAttendanceAnswers,
  templateOf,
  type AttendanceWizardAnswers,
} from './attendancetemplatewizard/attendanceWizard'

/**
 * Creates an attendance template one question at a time, as an alternative to the editor, which asks for
 * the name first and shows everything else only once the template is saved.
 *
 * <p>Whom the sheet lists, its fields and the preparation and follow-up time are written with the
 * editor's own sections and created after the template, in that order. Once it exists the editor opens.
 */
const {t} = useI18n()
const router = useRouter()
const {currentStationId} = useStations()

const wizard = useWizard<AttendanceWizardAnswers>({
  steps: attendanceWizardSteps((stepId, part) => t(`attendanceConfig.wizard.steps.${stepId}.${part}`)),
  initial: initialAttendanceAnswers,
  draftKey: `attendance-template:${currentStationId.value ?? ''}`,
})
const answers = computed({
  get: () => wizard.answers.value,
  set: value => {
    wizard.answers.value = value
  },
})

const availableGroups = ref<MemberGroup[]>([])
const choices = ref<TimeRuleChoices>({groups: [], tags: [], members: []})
const {failure: loadFailure} = useAsyncLoader(async () => {
  const [groups, ruleChoices] = await Promise.all([memberGroups.listGroups(), loadTimeRuleChoices()])
  availableGroups.value = groups
  choices.value = ruleChoices
})

const steps = AttendanceWizardSteps

function joined(values: string[]): string | null {
  const given = values.map(value => value.trim()).filter(value => value !== '')
  return given.length > 0 ? given.join(', ') : null
}

const whoText = computed(() => {
  const types = answers.value.userTypes.map(type => StationUserTypeLabels[type])
  const groups = answers.value.groups.map(entry => templateGroupName(availableGroups.value, entry.groupId))
  return joined([...types, ...groups])
})

const summary = computed((): WizardSummaryRow[] => {
  const label = (stepId: string) => t(`attendanceConfig.wizard.steps.${stepId}.label`)
  return [
    {stepId: steps.NAME, label: label(steps.NAME), value: answers.value.name.trim() || null},
    {stepId: steps.WHO, label: label(steps.WHO), value: whoText.value},
    {stepId: steps.FIELDS, label: label(steps.FIELDS), value: joined(answers.value.fields.map(field => field.name))},
    {stepId: steps.TIME, label: label(steps.TIME), value: null},
  ]
})

const busy = ref(false)
const failure = ref<Failure | null>(null)
const partlyCreated = ref<number | null>(null)
const shownFailure = computed(() => failure.value ?? loadFailure.value)

/**
 * Creates the template and its parts. Once the template exists the draft is gone, whatever happens to the
 * parts, so the wizard never offers to create it a second time.
 */
async function create() {
  busy.value = true
  failure.value = null
  try {
    const result = await createTemplateWithParts(templateOf(answers.value))
    wizard.finish()
    if (result.failedPart) {
      partlyCreated.value = result.templateId
      failure.value = saying(
        describeFailure(result.error, t),
        t('attendanceConfig.wizard.createdPartly', {part: t(`attendanceConfig.wizard.parts.${result.failedPart}`)}),
      )
      return
    }
    await openEditor(result.templateId)
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    busy.value = false
  }
}

async function openEditor(templateId: number) {
  await router.push(justCreatedLocation('station-attendance-config-edit', templateId))
}

async function cancel() {
  await router.push({name: 'station-attendance-config'})
}
</script>

<template>
  <ViewContent :title="t('pages.station-attendance-config-wizard.title')" :subtitle="t('pages.station-attendance-config-wizard.subtitle')">
    <div class="max-w-3xl space-y-6">
      <PartlyCreatedNotice v-if="partlyCreated !== null" :failure="failure" @open-editor="openEditor(partlyCreated)"/>

      <CreationWizardFrame
          v-else
          :busy="busy"
          :failure="shownFailure"
          :finish-label="t('attendanceConfig.wizard.create')"
          :wizard="wizard"
          @cancel="cancel"
          @finish="create"
      >
        <template #name>
          <TemplateNameField v-model="answers.name"/>
        </template>
        <template #who>
          <WhoStep v-model:groups="answers.groups" v-model:user-types="answers.userTypes" :available-groups="availableGroups"/>
        </template>
        <template #fields>
          <FieldsList
              v-model:fields="answers.fields"
              :available-groups="availableGroups"
              offer-presets
              @delete="index => (answers.fields = answers.fields.filter((_, i) => i !== index))"
          />
        </template>
        <template #time>
          <TemplateTimeRulesFields v-model="answers.timeRules" :choices="choices"/>
        </template>
        <template #summary>
          <WizardSummary :rows="summary" @edit="wizard.goTo">
            <template #value-time>
              <TimeRulesSummary :rules="answers.timeRules"/>
            </template>
          </WizardSummary>
        </template>
      </CreationWizardFrame>
    </div>
  </ViewContent>
</template>
