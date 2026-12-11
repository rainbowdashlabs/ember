/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, reactive, ref, toRaw, watch} from 'vue'
import {until} from '@vueuse/core'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import TemplateStep from './eventwizard/TemplateStep.vue'
import CreationWizardFrame from '@/components/wizard/CreationWizardFrame.vue'
import PartlyCreatedNotice from '@/components/wizard/PartlyCreatedNotice.vue'
import WizardSummary, {type WizardSummaryRow} from '@/components/wizard/WizardSummary.vue'
import {justCreatedLocation} from '@/components/wizard/useJustCreated'
import {useWizard} from '@/components/wizard/useWizard'
import {events} from '@/api'
import {StationModule, StationPermission} from '@/api/generated/schema'
import {isRecurringEvent} from '@/api/events'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useEventRoutes} from '@/composables/useEventRoutes'
import {useSession} from '@/composables/useSession'
import {useStations} from '@/composables/useStations'
import {describeFailure, saying, type Failure} from '@/util/failure'
import {federationNoteOf, useEventEditor} from './eventeditview/useEventEditor'
import {returnToOf} from '@/util/returnTo'
import EventPlaceFields from './eventshared/form/EventPlaceFields.vue'
import WhatStep from './eventwizard/WhatStep.vue'
import RegistrationStep from './eventwizard/RegistrationStep.vue'
import SheetStep from './eventwizard/SheetStep.vue'
import PartnersStep from './eventwizard/PartnersStep.vue'
import EventFeeSection from './eventshared/EventFeeSection.vue'
import {useEventFeeSetup} from './eventshared/useEventFeeSetup'
import {usePendingEventFee} from './eventshared/usePendingEventFee'
import {usePermissions} from '@/composables/usePermissions'
import {draftedFeeSummary} from '@/components/finance/dues'
import AudienceRestrictions from './eventshared/AudienceRestrictions.vue'
import {eventTypeLabelKey} from './eventshared/eventTypeLabel'
import {formatDateTime, stationDayOf} from '@/util/format'
import {isPlaceField} from './eventshared/eventQuestions'
import {useQuestionsRequireSignUp} from './eventshared/useQuestionsRequireSignUp'
import {audienceSummary, fieldsSummary, sharingSummary, sheetNameOf, turnoutSummary} from './eventshared/sectionSummaries'
import {
  EventWizardSteps,
  eventWizardSteps,
  initialEventAnswers,
  type EventWizardAnswers,
  type EventWizardOffers,
} from './eventwizard/eventWizard'

/**
 * Creates a single appointment one question at a time, as an alternative to the appointment editor.
 *
 * <p>Every step mounts a section of the editor's own form, and the appointment is filled, from a template
 * included, and written through the same editor state the editor uses, so the wizard and the editor ask
 * and save the same. A fee drafted on the way is asked once the appointment exists; the draft does not keep it.
 * Once the appointment exists its editor opens, or the page that sent the reader here.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const eventRoutes = useEventRoutes()
const {loaded, hasPermission, stationTimezone} = useSession()
const {currentStationId} = useStations()

const canFederate = computed(() => hasPermission(StationPermission.EVENTS_FEDERATE))
const editor = useEventEditor(() => null, canFederate, t)
const {form, data, federationShare, documentRequirements, registrationFields} = editor
const state = form.state

const {isModuleEnabled} = usePermissions()
const keepsFinances = computed(() => isModuleEnabled(StationModule.FINANCE))
const feeSetup = useEventFeeSetup(() => null, () => keepsFinances.value)
const fee = usePendingEventFee()

/** A fee drafted for a one-off appointment is let go once it becomes a repeating one, whose fee is asked per date. */
watch(() => isRecurringEvent(state.eventType), recurring => {
  if (recurring) fee.pending.value = null
})

/** The station's day the appointment starts on, which its fee is asked on. */
const startDay = computed(() => state.startTime ? stationDayOf(new Date(state.startTime), stationTimezone.value) : null)

const {loading, failure: loadFailure} = useAsyncLoader(async () => {
  await until(loaded).toBe(true)
  await Promise.all([data.load(), documentRequirements.load(null), federationShare.loadPartners(), keepsFinances.value ? feeSetup.load() : null])
})

const offers: EventWizardOffers = reactive({
  templates: computed(() => data.props.value.eventTemplates.length > 0),
  partners: computed(() => canFederate.value && federationShare.partners.value.length > 0),
  fee: computed(() => feeSetup.mayAsk.value && !isRecurringEvent(state.eventType)),
})

const wizard = useWizard<EventWizardAnswers>({
  steps: eventWizardSteps((stepId, part) => t(`eventWizard.steps.${stepId}.${part}`), offers),
  initial: initialEventAnswers,
  draftKey: `event:${eventRoutes.index}:${currentStationId.value ?? ''}`,
  onResume: restore,
})

/** A plain copy of what the editor holds, which the draft keeps. */
function plain<T>(value: T): T {
  return JSON.parse(JSON.stringify(toRaw(value))) as T
}

watch([() => state, registrationFields, form.appliedTemplateId], () => {
  wizard.answers.value = {
    ...wizard.answers.value,
    form: plain(state),
    questions: plain(registrationFields.value),
    eventTemplateId: form.appliedTemplateId.value,
  }
}, {deep: true})

/**
 * Puts a resumed draft back into the editor state the steps write to. What a template carries besides the
 * form (field starting values, partner share, files, documents to sign) is not kept in the draft and is
 * taken from the template again.
 */
async function restore(answers: EventWizardAnswers) {
  Object.assign(state, plain(answers.form))
  registrationFields.value = plain(answers.questions)
  form.appliedTemplateId.value = answers.eventTemplateId
  if (answers.eventTemplateId === null) return
  try {
    await documentRequirements.takeFrom({kind: 'event-templates', id: answers.eventTemplateId})
    federationNote.value = federationNoteOf(await editor.takeOverCarried(answers.eventTemplateId), t)
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

const {signUpHeld} = useQuestionsRequireSignUp(
    () => registrationFields.value.length > 0,
    computed({get: () => state.requiresRegistration, set: value => (state.requiresRegistration = value)}),
)

/** What the share card shows about the applied template's share that could not be taken over as it was. */
const federationNote = ref('')

/** The choice of how to start: without a template, which is 0, or from one of the station's templates. */
const NO_TEMPLATE = 0
const templateOptions = computed(() => [
  {value: NO_TEMPLATE, label: t('eventWizard.noTemplate'), hint: t('eventWizard.noTemplateHint'), testId: 'event-wizard-template-none'},
  ...data.props.value.eventTemplates.map(template => ({
    value: template.id,
    label: template.name,
    hint: template.title ?? undefined,
    testId: `event-wizard-template-${template.id}`,
  })),
])
const chosenTemplate = computed(() => (wizard.answers.value.started ? wizard.answers.value.eventTemplateId ?? NO_TEMPLATE : null))
const applying = ref(false)

/**
 * Starts from the chosen template, which fills the form the way applying it in the editor does. Choosing a
 * different start than before, or a template again after one came over only in part, empties the form first,
 * so two templates never pile up; the step shows that beforehand.
 */
async function chooseTemplate(templateId: number | null) {
  if (templateId === null) return
  failure.value = null
  if ((wizard.answers.value.started && templateId !== chosenTemplate.value) || form.appliedTemplateId.value !== null) {
    editor.reset()
    federationNote.value = ''
  }
  if (templateId !== NO_TEMPLATE) {
    applying.value = true
    try {
      federationNote.value = federationNoteOf(await editor.applyEventTemplate(templateId), t)
    } catch (e) {
      failure.value = describeFailure(e, t)
      return
    } finally {
      applying.value = false
    }
  }
  wizard.answers.value = {...wizard.answers.value, started: true}
}

const steps = EventWizardSteps
const sheetName = computed(() => sheetNameOf(data.props.value.templates, state.templateId))
const placesText = computed(() => {
  const places = state.fields.filter(isPlaceField).map(field => [field.name, field.value].filter(Boolean).join(': '))
  return places.length > 0 ? places.join('\n') : null
})

/** When the appointment takes place, with how it repeats, as the summary shows it. */
const whenText = computed(() => {
  if (!state.startTime) return null
  const span = [formatDateTime(state.startTime), formatDateTime(state.endTime)]
    .filter(Boolean).join(` ${t('events.until')} `)
  return `${span}\n${t(eventTypeLabelKey(state.eventType))}`
})

const summary = computed((): WizardSummaryRow[] => {
  const label = (stepId: string) => t(`eventWizard.steps.${stepId}.label`)
  const template = data.props.value.eventTemplates.find(entry => entry.id === wizard.answers.value.eventTemplateId)
  const rows: WizardSummaryRow[] = [
    {stepId: steps.TEMPLATE, label: label(steps.TEMPLATE), value: template?.name ?? t('eventWizard.noTemplate')},
    {stepId: steps.WHAT, label: t('events.name'), value: state.name || null},
    {stepId: steps.WHAT, id: 'when', label: t('eventWizard.summary.when'), value: whenText.value},
    {stepId: steps.WHERE, label: label(steps.WHERE), value: placesText.value},
    {stepId: steps.WHO, label: label(steps.WHO), value: audienceSummary(state.restriction, state.viewRestriction, t)},
    {
      stepId: steps.REGISTRATION,
      label: label(steps.REGISTRATION),
      value: state.requiresRegistration
        ? [t('eventWizard.summary.signUp'), turnoutSummary(state.minRegistrations, state.thresholdDays, t)].filter(Boolean).join('\n')
        : t('eventWizard.summary.noSignUp'),
    },
    {stepId: steps.ATTENDANCE, label: label(steps.ATTENDANCE), value: fieldsSummary(sheetName.value, state.fields.length, t)},
    {
      stepId: steps.FEE,
      label: label(steps.FEE),
      value: fee.pending.value ? draftedFeeSummary(fee.pending.value) : null,
    },
    {
      stepId: steps.PARTNERS,
      label: label(steps.PARTNERS),
      value: sharingSummary(federationShare.state.federationShared, federationShare.state.federationScope, federationShare.state.federationPartnerIds, t, federationShare.state.federationGroupUids),
    },
  ]
  const asked = new Set(wizard.steps.value.map(step => step.id))
  return rows.filter(row => asked.has(row.stepId))
})

const busy = ref(false)
const failure = ref<Failure | null>(null)
const partlyCreated = ref<number | null>(null)
const shownFailure = computed(() => failure.value ?? loadFailure.value)

/** Where the reader goes once the appointment exists: back where they came from, or its editor. */
function afterCreating(eventId: number) {
  return returnToOf(route.query) ?? justCreatedLocation(eventRoutes.edit, eventId)
}

/**
 * Creates the appointment and then writes what hangs off it, as the editor's save does. Once the
 * appointment exists the draft is gone, whatever happens to the rest, so the wizard never offers to create
 * it a second time.
 */
async function create() {
  busy.value = true
  failure.value = null
  let eventId: number
  try {
    eventId = (await events.createEvent(form.buildPayload())).id
  } catch (e) {
    failure.value = describeFailure(e, t)
    busy.value = false
    return
  }
  wizard.finish()
  try {
    await editor.writeParts(eventId, false)
    if (offers.fee && startDay.value) await fee.askOn({eventId, eventDate: startDay.value})
    await router.push(afterCreating(eventId))
  } catch (e) {
    partlyCreated.value = eventId
    failure.value = saying(describeFailure(e, t), t('eventWizard.createdPartly'))
  } finally {
    busy.value = false
  }
}

async function openEditor(eventId: number) {
  await router.push(justCreatedLocation(eventRoutes.edit, eventId))
}

/** Leaves the wizard for where the reader came from, such as the setup step, or the appointment list. */
async function cancel() {
  await router.push(returnToOf(route.query) ?? {name: eventRoutes.index})
}
</script>

<template>
  <ViewContent :title="t('pages.event-wizard.title')" :subtitle="t('pages.event-wizard.subtitle')">
    <div class="max-w-3xl space-y-6">
      <PartlyCreatedNotice v-if="partlyCreated !== null" :failure="failure" @open-editor="openEditor(partlyCreated)"/>

      <CreationWizardFrame
          v-else-if="!loading"
          :busy="busy || applying"
          :failure="shownFailure"
          :finish-label="t('eventWizard.create')"
          :wizard="wizard"
          @cancel="cancel"
          @finish="create"
      >
        <template #template>
          <TemplateStep :options="templateOptions" :chosen="chosenTemplate" :started="wizard.answers.value.started" @picked="chooseTemplate"/>
        </template>
        <template #what>
          <WhatStep :editor="editor"/>
        </template>
        <template #where>
          <EventPlaceFields v-model="state.fields" :attendance-fields="data.props.value.attendanceFields"/>
        </template>
        <template #who>
          <AudienceRestrictions
              v-model:registration="state.restriction"
              v-model:visibility="state.viewRestriction"
              :groups="data.props.value.groups"
              :tags="data.props.value.tags"
          />
        </template>
        <template #registration>
          <RegistrationStep :editor="editor" :sign-up-held="signUpHeld" :time-zone="stationTimezone"/>
        </template>
        <template #attendance>
          <SheetStep :editor="editor"/>
        </template>
        <template #fee>
          <EventFeeSection v-model:pending="fee.pending.value" :setup="feeSetup" :event-id="null" :date="startDay" :event-name="state.name" :owner="null"/>
        </template>
        <template #partners>
          <PartnersStep :can-federate="canFederate" :editor="editor" :note="federationNote"/>
        </template>
        <template #summary>
          <WizardSummary :rows="summary" @edit="wizard.goTo"/>
        </template>
      </CreationWizardFrame>
    </div>
  </ViewContent>
</template>
