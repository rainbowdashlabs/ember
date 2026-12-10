/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, reactive, ref, toRaw, watch} from 'vue'
import {until} from '@vueuse/core'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import CreationWizardFrame from '@/components/wizard/CreationWizardFrame.vue'
import PartlyCreatedNotice from '@/components/wizard/PartlyCreatedNotice.vue'
import WizardSummary, {type WizardSummaryRow} from '@/components/wizard/WizardSummary.vue'
import {justCreatedLocation} from '@/components/wizard/useJustCreated'
import {useWizard} from '@/components/wizard/useWizard'
import {eventGroups} from '@/api'
import {StationModule, StationPermission, type EventGroupSettings} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useSession} from '@/composables/useSession'
import {useStations} from '@/composables/useStations'
import {describeFailure, saying, type Failure} from '@/util/failure'
import {showToast} from '@/util/toast'
import {formatDateTime, localInputToInstant, stationDayOf} from '@/util/format'
import {usePermissions} from '@/composables/usePermissions'
import {draftedFeeSummary} from '@/components/finance/dues'
import {useEventGroupEditor} from './eventgroupeditview/useEventGroupEditor'
import EventGroupTemplateStart from './eventgroupeditview/EventGroupTemplateStart.vue'
import EventGroupSignUpFields from './eventgroupeditview/EventGroupSignUpFields.vue'
import EventGroupAudienceFields from './eventgroupeditview/EventGroupAudienceFields.vue'
import EventGroupQuestionsCard from './eventgroupeditview/EventGroupQuestionsCard.vue'
import EventGroupShareCard from './eventgroupeditview/EventGroupShareCard.vue'
import {partCreateRequest} from './eventgroupeditview/newPart'
import {audienceSummary, questionsSummary, sharingSummary, turnoutSummary} from './eventshared/sectionSummaries'
import AboutStep from './eventgroupwizard/AboutStep.vue'
import BlocksStep from './eventgroupwizard/BlocksStep.vue'
import AppointmentsStep from './eventgroupwizard/AppointmentsStep.vue'
import EventFeeSection from './eventshared/EventFeeSection.vue'
import {useEventFeeSetup} from './eventshared/useEventFeeSetup'
import {usePendingEventFee} from './eventshared/usePendingEventFee'
import {
  EventGroupWizardSteps,
  eventGroupWizardSteps,
  initialEventGroupAnswers,
  remapSetIndexes,
  type EventGroupWizardAnswers,
  type EventGroupWizardOffers,
} from './eventgroupwizard/eventGroupWizard'

/**
 * Creates an event group one question at a time, its appointments included, as an alternative to the event
 * group editor, which saves the group empty first and takes appointments one by one afterwards.
 *
 * <p>Every step mounts a section of the editor's own form and the group is filled and created through the
 * editor's own state. Once the group exists its appointments are created into the blocks chosen for them, the
 * required ones marked, the fee drafted on the way asked on the earliest of them, and the group's settings,
 * documents, share and the template's files written; then the editor opens.
 */
const {t} = useI18n()
const router = useRouter()
const {loaded, hasPermission, stationTimezone} = useSession()
const {currentStationId} = useStations()

const canFederate = computed(() => hasPermission(StationPermission.EVENTS_FEDERATE))
const editor = useEventGroupEditor(canFederate, t('eventGroups.defaultSet'))
const {details, sets, registration, view, questions, fields, federationShare, fromTemplate, withdrawalDeadline} = editor

const {isModuleEnabled} = usePermissions()
const keepsFinances = computed(() => isModuleEnabled(StationModule.FINANCE))
const feeSetup = useEventFeeSetup(() => null, () => keepsFinances.value)
const fee = usePendingEventFee()

const {loading, failure: loadFailure} = useAsyncLoader(async () => {
  await until(loaded).toBe(true)
  await editor.loadChoices()
  await Promise.all([
    editor.requirements.load(null), federationShare.loadPartners(), fromTemplate.loadTemplates(), keepsFinances.value ? feeSetup.load() : null,
  ])
})

const offers: EventGroupWizardOffers = reactive({
  templates: computed(() => fromTemplate.templates.value.length > 0),
  partners: computed(() => canFederate.value && federationShare.partners.value.length > 0),
  fee: computed(() => feeSetup.mayAsk.value),
})

const wizard = useWizard<EventGroupWizardAnswers>({
  steps: eventGroupWizardSteps((stepId, part) => t(`eventGroupWizard.steps.${stepId}.${part}`), offers),
  initial: () => initialEventGroupAnswers(t('eventGroups.defaultSet')),
  draftKey: `event-group:${currentStationId.value ?? ''}`,
  onResume: restore,
})

/** A plain copy of what the editor holds, which the draft keeps. */
function plain<T>(value: T): T {
  return JSON.parse(JSON.stringify(toRaw(value))) as T
}

watch([details, sets, registration, view, questions, fields, () => editor.dateSettings.request(), () => federationShare.state], () => {
  wizard.answers.value = {
    ...wizard.answers.value,
    details: plain(details.value),
    sets: plain(sets.value),
    registration: plain(registration.value),
    view: plain(view.value),
    questions: plain(questions.value),
    fields: plain(fields.value),
    settings: plain(editor.dateSettings.request()),
    share: plain(federationShare.state),
  }
}, {deep: true})

/** Keeps every appointment in its block when blocks are moved or removed. */
watch(sets, (now, before) => {
  parts.value = remapSetIndexes(parts.value, before.map(set => toRaw(set)), now.map(set => toRaw(set)))
})

/**
 * Puts a resumed draft back into the editor state the steps write to. The template's documents and files are
 * not kept in the draft and are taken from the template again.
 */
async function restore(answers: EventGroupWizardAnswers) {
  details.value = plain(answers.details)
  sets.value = plain(answers.sets)
  registration.value = plain(answers.registration)
  view.value = plain(answers.view)
  questions.value = plain(answers.questions)
  fields.value = plain(answers.fields)
  editor.dateSettings.fill({...answers.settings, fieldDefaults: answers.settings.fieldDefaults ?? []} as EventGroupSettings)
  Object.assign(federationShare.state, plain(answers.share))
  if (answers.templateId === null) return
  try {
    await editor.requirements.takeFrom({kind: 'event-templates', id: answers.templateId})
    await fromTemplate.read(answers.templateId)
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
}

const applying = ref(false)

/** Fills the group from an appointment template, the way the editor's template start does. */
async function applyTemplate(templateId: number) {
  failure.value = null
  applying.value = true
  try {
    await editor.applyTemplate(templateId)
    wizard.answers.value = {...wizard.answers.value, templateId}
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    applying.value = false
  }
}

const parts = computed({
  get: () => wizard.answers.value.parts,
  set: value => {
    wizard.answers.value = {...wizard.answers.value, parts: value}
  },
})

/** The appointments' starts, which the deadline preview works out the next closing from. */
const partStarts = computed(() => parts.value
  .filter(part => part.start !== '')
  .map(part => ({places: null, startTime: localInputToInstant(part.start)})))

const steps = EventGroupWizardSteps

/** The station's day the earliest appointment starts on, which the group's fee hangs on. */
const firstPartDay = computed(() => {
  const starts = parts.value.map(part => part.start).filter(start => start !== '').sort()
  return starts[0] ? stationDayOf(new Date(starts[0]), stationTimezone.value) : null
})

const summary = computed((): WizardSummaryRow[] => {
  const label = (stepId: string) => t(`eventGroupWizard.steps.${stepId}.label`)
  const rows: WizardSummaryRow[] = [
    {
      stepId: steps.TEMPLATE,
      label: label(steps.TEMPLATE),
      value: fromTemplate.templates.value.find(template => template.id === wizard.answers.value.templateId)?.name ?? null,
    },
    {stepId: steps.ABOUT, label: label(steps.ABOUT), value: details.value.name || null},
    {stepId: steps.BLOCKS, label: label(steps.BLOCKS), value: sets.value.map(set => set.name).join(', ') || null},
    {
      stepId: steps.APPOINTMENTS,
      label: label(steps.APPOINTMENTS),
      value: parts.value.map(part => [
        part.name,
        formatDateTime(part.start),
        sets.value[part.setIndex]?.name,
        part.required ? t('eventGroups.required') : '',
      ].filter(Boolean).join(', ')).join('\n') || null,
    },
    {
      stepId: steps.SIGN_UP,
      label: label(steps.SIGN_UP),
      value: [
        details.value.registrationLimit ? `${t('eventGroups.limit')}: ${details.value.registrationLimit}` : '',
        details.value.requiresConfirmation ? t('events.requiresConfirmation') : '',
        turnoutSummary(details.value.minRegistrations, details.value.thresholdDays, t),
      ].filter(Boolean).join('\n') || null,
    },
    {
      stepId: steps.FEE,
      label: label(steps.FEE),
      value: fee.pending.value ? draftedFeeSummary(fee.pending.value) : null,
    },
    {stepId: steps.WHO, label: label(steps.WHO), value: audienceSummary(registration.value, view.value, t)},
    {stepId: steps.QUESTIONS, label: label(steps.QUESTIONS), value: questionsSummary(questions.value.length, t)},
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

/**
 * Creates the event group, then its settings, documents and share, then its appointments into the blocks
 * chosen for them with the required ones marked, then the fee drafted on the way on the earliest of them, then the
 * template's files. Once the group exists the draft is gone, whatever happens to the rest, so the wizard never offers
 * to create it a second time. An appointment that cannot be created does not hold up the others; the ones that failed
 * are named afterwards.
 */
async function create() {
  busy.value = true
  failure.value = null
  let eventGroupId: number
  let setIds: number[]
  try {
    const created = await editor.createEventGroup(null)
    eventGroupId = created.eventGroup.id
    setIds = created.sets.map(set => set.id)
  } catch (e) {
    failure.value = describeFailure(e, t)
    busy.value = false
    return
  }
  wizard.finish()
  let firstError: unknown = null
  let settingsFailed = false
  const failedParts: string[] = []
  try {
    await editor.writeSettings(eventGroupId, false)
  } catch (e) {
    firstError = e
    settingsFailed = true
  }
  let firstPart: {eventId: number; start: string} | null = null
  for (const part of parts.value) {
    try {
      const setId = setIds[part.setIndex] ?? setIds[0]!
      const createdPart = await eventGroups.createPart(eventGroupId, partCreateRequest(part, setId))
      if (part.required) await eventGroups.setPartRequired(eventGroupId, createdPart.eventId, true)
      if (firstPart === null || part.start < firstPart.start) firstPart = {eventId: createdPart.eventId, start: part.start}
    } catch (e) {
      firstError ??= e
      failedParts.push(part.name)
    }
  }
  try {
    if (offers.fee && firstPart) await fee.askOn(firstPart.eventId, stationDayOf(new Date(firstPart.start), stationTimezone.value))
  } catch (e) {
    firstError ??= e
    settingsFailed = true
  }
  try {
    const gone = await fromTemplate.attachFiles(eventGroupId)
    if (gone.length > 0) showToast(t('eventGroups.fromTemplateFilesGone', {files: gone.join(', ')}), 'error')
  } catch (e) {
    firstError ??= e
    settingsFailed = true
  }
  busy.value = false
  if (firstError === null) {
    await openEditor(eventGroupId)
    return
  }
  partlyCreated.value = eventGroupId
  const missing = [
    failedParts.length > 0 ? t('eventGroupWizard.appointmentsMissing', {appointments: failedParts.join(', ')}) : '',
    settingsFailed ? t('eventGroupWizard.settingsMissing') : '',
  ].filter(Boolean).join(' ')
  failure.value = saying(describeFailure(firstError, t), t('eventGroupWizard.createdPartly', {missing}))
}

async function openEditor(eventGroupId: number) {
  await router.push(justCreatedLocation('event-group-edit', eventGroupId, {eventGroupId}))
}

async function cancel() {
  await router.push({name: 'events'})
}
</script>

<template>
  <ViewContent :title="t('pages.event-group-wizard.title')" :subtitle="t('pages.event-group-wizard.subtitle')">
    <div class="max-w-3xl space-y-6">
      <PartlyCreatedNotice v-if="partlyCreated !== null" :failure="failure" @open-editor="openEditor(partlyCreated)"/>

      <CreationWizardFrame
          v-else-if="!loading"
          :busy="busy || applying"
          :failure="shownFailure"
          :finish-label="t('eventGroupWizard.create')"
          :wizard="wizard"
          @cancel="cancel"
          @finish="create"
      >
        <template #template>
          <EventGroupTemplateStart v-bind="fromTemplate.props.value" @apply="applyTemplate"/>
        </template>
        <template #about>
          <AboutStep :editor="editor"/>
        </template>
        <template #blocks>
          <BlocksStep v-model="sets"/>
        </template>
        <template #appointments>
          <AppointmentsStep v-model="parts" :sets="sets"/>
        </template>
        <template #signUp>
          <EventGroupSignUpFields v-model="details" v-model:withdrawal="withdrawalDeadline" :parts="partStarts" :time-zone="stationTimezone"/>
        </template>
        <template #who>
          <EventGroupAudienceFields v-model:registration="registration" v-model:view="view" :groups="editor.groups.value" :tags="editor.tags.value"/>
        </template>
        <template #questions>
          <EventGroupQuestionsCard v-model="questions" compact/>
        </template>
        <template #fee>
          <EventFeeSection v-model:pending="fee.pending.value" :setup="feeSetup" :event-id="null" :date="firstPartDay" :event-name="details.name ?? ''" :owner="null" group/>
        </template>
        <template #partners>
          <EventGroupShareCard :can-federate="canFederate" compact :federation-share="federationShare"/>
        </template>
        <template #summary>
          <WizardSummary :rows="summary" @edit="wizard.goTo"/>
        </template>
      </CreationWizardFrame>
    </div>
  </ViewContent>
</template>
