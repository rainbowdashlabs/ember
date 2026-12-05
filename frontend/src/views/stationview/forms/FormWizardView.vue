/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, toRaw, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import ChoiceCards from '@/components/input/ChoiceCards.vue'
import CreationWizardFrame from '@/components/wizard/CreationWizardFrame.vue'
import PartlyCreatedNotice from '@/components/wizard/PartlyCreatedNotice.vue'
import WizardSummary, {type WizardSummaryRow} from '@/components/wizard/WizardSummary.vue'
import {justCreatedLocation} from '@/components/wizard/useJustCreated'
import {useWizard} from '@/components/wizard/useWizard'
import {forms, memberGroups, stationMembers, userTags} from '@/api'
import {QUESTION_TYPES_BY_PURPOSE} from '@/api/forms'
import {FormPurpose, type MemberGroup, type MemberWithName, type UserTag} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useStations} from '@/composables/useStations'
import {describeFailure, saying, type Failure} from '@/util/failure'
import Alert from '@/components/feedback/Alert.vue'
import {namesSomebody} from '@/components/input/restriction'
import FormQuestionsSection from './builderview/FormQuestionsSection.vue'
import BasicsStep from './formwizard/BasicsStep.vue'
import FormCompletionEditor from './builderview/FormCompletionEditor.vue'
import {useFormLayout} from './builderview/useFormLayout'
import {
  answeredByMembers,
  FORM_EDIT_ROUTES,
  FORM_LIST_ROUTES,
  formSettingsRequest,
  restrictionsRequest,
  saveFormReach,
} from './builderview/formRequests'
import {
  formWizardSteps,
  FormWizardSteps,
  initialFormAnswers,
  questionCount,
  unfittingQuestions,
  type FormWizardAnswers,
} from './formwizard/formWizard'

/**
 * Creates a form or poll one question at a time, as an alternative to the form builder: what it is for, its
 * title, period and who answers, its questions on one page, and what follows sending. Every step mounts a
 * section of the builder itself, and the form is created with the builder's own requests. Further pages and
 * branching are left to the builder, which opens once the form exists.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const {currentStationId} = useStations()

const layout = useFormLayout()
const emptyPages = JSON.parse(JSON.stringify(toRaw(layout.pages.value)))

/** A purpose the page that opened the wizard already settled, such as the poll list's button. */
const askedPurpose = typeof route.query.purpose === 'string' && route.query.purpose in FormPurpose
  ? route.query.purpose as FormPurpose
  : null

const wizard = useWizard<FormWizardAnswers>({
  steps: formWizardSteps((stepId, part) => t(`formWizard.steps.${stepId}.${part}`)),
  initial: () => initialFormAnswers(askedPurpose, JSON.parse(JSON.stringify(emptyPages))),
  draftKey: `form:${currentStationId.value ?? ''}`,
  onResume: answers => {
    layout.pages.value = JSON.parse(JSON.stringify(answers.pages))
  },
})
const answers = computed(() => wizard.answers.value)
const settings = computed(() => wizard.answers.value.settings)

watch(layout.pages, pages => {
  wizard.answers.value = {...wizard.answers.value, pages: JSON.parse(JSON.stringify(toRaw(pages)))}
}, {deep: true})

const allGroups = ref<MemberGroup[]>([])
const allTags = ref<UserTag[]>([])
const allMembers = ref<MemberWithName[]>([])
const {failure: loadFailure} = useAsyncLoader(async () => {
  const [groups, tags, members] = await Promise.all([
    memberGroups.listGroups(),
    userTags.listChoosableTags(),
    stationMembers.listMembers(),
  ])
  allGroups.value = groups
  allTags.value = tags
  allMembers.value = members
})

const purpose = computed(() => wizard.answers.value.purpose ?? FormPurpose.INTERNAL)
const unfitting = computed(() => unfittingQuestions(wizard.answers.value.pages, wizard.answers.value.purpose))
const purposeOptions = computed(() => Object.values(FormPurpose).map(value => ({
  value,
  label: t(`formWizard.purposes.${value}`),
  hint: t(`formWizard.purposes.${value}Hint`),
  testId: `form-wizard-purpose-${value}`,
})))

/** Writes one answer into the wizard's answers, where the builder's sections bind to them. */
function set<K extends keyof FormWizardAnswers>(key: K, value: FormWizardAnswers[K]) {
  wizard.answers.value = {...wizard.answers.value, [key]: value}
}

function setSetting<K extends keyof FormWizardAnswers['settings']>(key: K, value: FormWizardAnswers['settings'][K]) {
  set('settings', {...wizard.answers.value.settings, [key]: value})
}

function questionsText(count: number): string {
  return count === 1 ? t('formWizard.summary.questionsOne') : t('formWizard.summary.questions', {count})
}

const steps = FormWizardSteps
const summary = computed((): WizardSummaryRow[] => {
  const label = (stepId: string) => t(`formWizard.steps.${stepId}.label`)
  const a = wizard.answers.value
  return [
    {stepId: steps.PURPOSE, label: label(steps.PURPOSE), value: a.purpose ? t(`formWizard.purposes.${a.purpose}`) : null},
    {stepId: steps.BASICS, label: t('formWizard.summary.title'), value: a.settings.title.trim() || null},
    ...(answeredByMembers(purpose.value)
      ? [{
          stepId: steps.BASICS,
          id: 'who',
          label: t('formWizard.summary.who'),
          value: namesSomebody(a.restriction) ? t('formWizard.summary.restricted') : t('formWizard.summary.allMembers'),
        }]
      : []),
    {stepId: steps.QUESTIONS, label: label(steps.QUESTIONS), value: questionsText(questionCount(a.pages))},
    {stepId: steps.AFTER, label: label(steps.AFTER), value: a.settings.completionMessage.trim() || a.completionLink.trim() || null},
  ]
})

const busy = ref(false)
const failure = ref<Failure | null>(null)
const partlyCreated = ref<number | null>(null)
const shownFailure = computed(() => failure.value ?? loadFailure.value)

/**
 * Creates the form, then its reach, its questions and who may answer it, with the builder's own requests.
 * Once the form exists the draft is gone, whatever happens to the rest, so the wizard never offers to
 * create it a second time.
 */
async function create() {
  const a = wizard.answers.value
  const chosen = purpose.value
  busy.value = true
  failure.value = null
  let formId: number
  try {
    formId = (await forms.createForm(formSettingsRequest({...a.settings, purpose: chosen}, a.completionLink.trim()))).id
  } catch (e) {
    failure.value = describeFailure(e, t)
    busy.value = false
    return
  }
  wizard.finish()
  try {
    await saveFormReach(formId, chosen, a.visibility)
    await forms.saveLayout(formId, layout.toRequest())
    if (answeredByMembers(chosen)) await forms.setRestrictions(formId, restrictionsRequest(a.restriction))
    await router.push(justCreatedLocation(FORM_EDIT_ROUTES[chosen], formId))
  } catch (e) {
    partlyCreated.value = formId
    failure.value = saying(describeFailure(e, t), t('formWizard.createdPartly'))
  } finally {
    busy.value = false
  }
}

async function openEditor(formId: number) {
  await router.push(justCreatedLocation(FORM_EDIT_ROUTES[purpose.value], formId))
}

async function cancel() {
  await router.push({name: FORM_LIST_ROUTES[askedPurpose ?? FormPurpose.INTERNAL]})
}
</script>

<template>
  <ViewContent :title="t('pages.forms-wizard.title')" :subtitle="t('pages.forms-wizard.subtitle')">
    <div class="max-w-3xl space-y-6">
      <PartlyCreatedNotice v-if="partlyCreated !== null" :failure="failure" @open-editor="openEditor(partlyCreated)"/>

      <CreationWizardFrame
          v-else
          :busy="busy"
          :failure="shownFailure"
          :finish-label="t('formWizard.create')"
          :wizard="wizard"
          @cancel="cancel"
          @finish="create"
      >
        <template #purpose>
          <ChoiceCards :label="t('formWizard.steps.purpose.title')" :model-value="answers.purpose" :options="purposeOptions"
                       @picked="value => set('purpose', value)"/>
        </template>
        <template #basics>
          <BasicsStep
              :groups="allGroups" :members="allMembers" :purpose="purpose" :restriction="answers.restriction"
              :settings="settings" :tags="allTags" :visibility="answers.visibility"
              @update:restriction="value => set('restriction', value)"
              @setting="setSetting"
              @update:visibility="value => set('visibility', value)"
          />
        </template>
        <template #questions>
          <div class="space-y-3">
            <Alert v-if="unfitting.length > 0" variant="error" data-testid="form-wizard-unfitting">
              {{ t('formWizard.unfitting', {questions: unfitting.map(question => question.title || t('formWizard.untitled')).join(', ')}) }}
            </Alert>
            <FormQuestionsSection :layout="layout" :question-types="QUESTION_TYPES_BY_PURPOSE[purpose]" :shuffle-questions="settings.shuffleQuestions"/>
          </div>
        </template>
        <template #after>
          <FormCompletionEditor
              :link="answers.completionLink" :link-label="settings.completionLinkLabel" :message="settings.completionMessage"
              @update:link="value => set('completionLink', value)"
              @update:link-label="value => setSetting('completionLinkLabel', value)"
              @update:message="value => setSetting('completionMessage', value)"
          />
        </template>
        <template #summary>
          <WizardSummary :rows="summary" @edit="wizard.goTo"/>
        </template>
      </CreationWizardFrame>
    </div>
  </ViewContent>
</template>
