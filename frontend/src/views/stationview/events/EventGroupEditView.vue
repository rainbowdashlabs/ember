/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {until} from '@vueuse/core'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import FormSection from '@/components/container/FormSection.vue'
import {audienceSummary} from './eventshared/sectionSummaries'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import EventGroupSetsSection from './eventgroupeditview/EventGroupSetsSection.vue'
import EventGroupAboutSection from './eventgroupeditview/EventGroupAboutSection.vue'
import EventGroupSignUpFields from './eventgroupeditview/EventGroupSignUpFields.vue'
import EventGroupAudienceFields from './eventgroupeditview/EventGroupAudienceFields.vue'
import StartingAppointmentNotice from './eventgroupeditview/StartingAppointmentNotice.vue'
import EventGroupPartsEditor from './eventgroupeditview/EventGroupPartsEditor.vue'
import CreatedNotice from '@/components/wizard/CreatedNotice.vue'
import {eventGroupRequirementOwner, useEventGroupEditor} from './eventgroupeditview/useEventGroupEditor'
import EventGroupShareCard from './eventgroupeditview/EventGroupShareCard.vue'
import {eventGroupFederationPort} from './eventeditview/eventOwnerPorts'
import EventGroupQuestionsCard from './eventgroupeditview/EventGroupQuestionsCard.vue'
import EventGroupFilesSection from './eventgroupeditview/EventGroupFilesSection.vue'
import EventGroupTemplateStart from './eventgroupeditview/EventGroupTemplateStart.vue'
import {toRestriction} from '@/components/input/restriction'
import type {EventGroupSet, StationEvent} from '@/api/generated/schema'
import {EventType, StationModule, StationPermission} from '@/api/generated/schema'
import {eventGroups, events} from '@/api'
import {useSession} from '@/composables/useSession'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {describeFailure, type Failure} from '@/util/failure'
import {showToast} from '@/util/toast'
import {stationDayOf} from '@/util/format'
import {usePermissions} from '@/composables/usePermissions'
import EventFeeSection from './eventshared/EventFeeSection.vue'
import {usePendingEventFee} from './eventshared/usePendingEventFee'
import {feeDatesOfParts, type EventFeeDate} from './eventshared/feeDates'

/**
 * Creates or edits an event group: its name, description and sign-up (places, deadline, confirmation),
 * its sets with their minimums, who may see and sign up, how it is shared with partners, and, once it
 * exists, its parts. Saving stores the event group itself in one request, so a refusal leaves nothing
 * half saved, and hands the sign-up and the audiences down to every part. Changing parts reads only the
 * parts again and leaves unsaved edits in the form alone. The group's fee hangs on its earliest part and is set in a
 * section of the form after the questions, where the fees of its other parts show too; a new group started from an appointment drafts it and
 * asks it once the group exists, again on a save tried again after it failed.
 */
const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const {loaded, hasPermission, stationTimezone} = useSession()
const canFederate = computed(() => hasPermission(StationPermission.EVENTS_FEDERATE))
const eventGroupId = computed(() => (route.params.eventGroupId ? Number(route.params.eventGroupId) : null))
const editor = useEventGroupEditor(canFederate, t('eventGroups.defaultSet'))
const {
  federationShare, detail, groups, tags, members, groupMembers, details, sets, registration, view, questions, fields,
  dateSettings, requirements, fromTemplate, applyTemplate, withdrawalDeadline,
} = editor
const startingAppointment = ref<StationEvent | null>(null)
const {isModuleEnabled} = usePermissions()
const keepsFinances = computed(() => isModuleEnabled(StationModule.FINANCE))
const fee = usePendingEventFee()

/** The appointment a new group started from, kept for its fee until a save asked it, after the group took it in. */
const startedFrom = ref<EventFeeDate | null>(null)

/**
 * The appointment dates the group's fee may hang on, earliest first: its parts, or for a new group the appointment it
 * starts from, which becomes its first part.
 */
const feeDates = computed((): EventFeeDate[] => {
  if (eventGroupId.value != null) return feeDatesOfParts(detail.value?.parts ?? [], stationTimezone.value)
  const start = startingAppointment.value
  if (start?.startTime) return [{eventId: start.id, name: start.name ?? '', date: stationDayOf(new Date(start.startTime), stationTimezone.value)}]
  return startedFrom.value ? [startedFrom.value] : []
})
const feePart = computed(() => feeDates.value[0] ?? null)
/** The dates whose fees the section lists besides its own: the group's other parts, or the starting appointment. */
const otherFeeDates = computed(() => eventGroupId.value == null ? feeDates.value : feeDates.value.slice(1))
const saving = ref(false)
const cancelTarget = computed(() =>
    eventGroupId.value == null ? {name: 'events'} : {name: 'event-group', params: {eventGroupId: eventGroupId.value}})

/** Reports which of a template's files could not be attached because the library no longer holds them. */
function reportGoneFiles(gone: string[]) {
  if (gone.length > 0) showToast(t('eventGroups.fromTemplateFilesGone', {files: gone.join(', ')}), 'error')
}

const saveFailure = ref<Failure | null>(null)

const {loading, failure} = useAsyncLoader(async () => {
  await until(loaded).toBe(true)
  await editor.loadChoices()
  if (eventGroupId.value != null) {
    editor.fill(await eventGroups.getEventGroup(eventGroupId.value))
    await dateSettings.load(eventGroupId.value)
    await requirements.load(eventGroupRequirementOwner(eventGroupId.value))
    await federationShare.load(eventGroupFederationPort(eventGroupId.value))
    await editor.loadWithdrawalDeadline(eventGroupId.value)
  } else {
    await requirements.load(null)
    await federationShare.loadPartners()
    await fromTemplate.loadTemplates()
    await takeStartingAppointment()
  }
})

/**
 * A new event group started from an appointment ("new event group with this appointment") names it,
 * starts from its name and audiences, and takes it in as its first part when it is created, in the
 * same request: where it cannot join, no group is left behind. Only a one-time appointment of this
 * station is taken; any other address is ignored.
 */
async function takeStartingAppointment() {
  const id = Number(route.query.appointment)
  if (!Number.isInteger(id) || id <= 0) return
  const [event, audiences] = await Promise.all([
    events.getEvent(id).catch(() => null),
    events.getRestrictions(id).catch(() => null),
  ])
  if (!event || event.eventType !== EventType.ONE_TIME) return
  startingAppointment.value = event
  if (!details.value.name) details.value = {...details.value, name: event.name ?? ''}
  if (audiences) {
    registration.value = toRestriction(audiences.register)
    view.value = toRestriction(audiences.view)
  }
}

function dropStartingAppointment() {
  startingAppointment.value = null
}

/**
 * Reads the event group again after a part changed, touching nothing the form holds unsaved, except a
 * set minimum that now asks for more parts than the set holds and is not the one the set keeps while it
 * fills up: the form takes the server's, or the part count where that is lower, and reports it, or the next
 * save would be refused. A minimum the server raised to the parts a set requires is taken the same way.
 */
async function refreshParts() {
  if (eventGroupId.value == null) return
  const before = new Map((detail.value?.sets ?? []).map(set => [set.id, set.minimum]))
  const maximumsBefore = new Map((detail.value?.sets ?? []).map(set => [set.id, set.maximum]))
  detail.value = await eventGroups.getEventGroup(eventGroupId.value)
  for (const set of detail.value.sets) {
    takeRaisedMaximum(set, maximumsBefore.get(set.id) ?? null)
    const parts = partCounts.value[set.id] ?? 0
    const row = sets.value.find(candidate => candidate.id === set.id)
    if (row && set.minimum > (before.get(set.id) ?? set.minimum) && row.minimum < set.minimum) {
      sets.value = sets.value.map(candidate => (candidate.id === set.id ? {...candidate, minimum: set.minimum} : candidate))
      showToast(t('eventGroups.setMinimumRaised', {set: set.name, from: before.get(set.id), to: set.minimum}))
      continue
    }
    if (!row || parts === 0 || row.minimum <= parts || row.minimum === set.minimum) continue
    const to = Math.min(set.minimum, parts)
    sets.value = sets.value.map(candidate => (candidate.id === set.id ? {...candidate, minimum: to} : candidate))
    showToast(t('eventGroups.setMinimumLowered', {set: set.name, from: before.get(set.id) ?? row.minimum, to}))
  }
}

/**
 * Takes a maximum the server raised because a part of the set became required, the same way a raised
 * minimum is taken, and reports it. A maximum the form already holds at least as high is left alone.
 */
function takeRaisedMaximum(set: EventGroupSet, before: number | null) {
  const row = sets.value.find(candidate => candidate.id === set.id)
  if (!row || set.maximum == null || before == null || set.maximum <= before) return
  if (row.maximum != null && row.maximum >= set.maximum) return
  sets.value = sets.value.map(candidate => (candidate.id === set.id ? {...candidate, maximum: set.maximum} : candidate))
  showToast(t('eventGroups.setMaximumRaised', {set: set.name, from: before, to: set.maximum}))
}

/** The minimum each saved set was stored with, which a set still filling up may keep. */
const storedMinimums = computed<Record<number, number>>(() =>
    Object.fromEntries((detail.value?.sets ?? []).map(set => [set.id, set.minimum])))

/** How many parts each saved set holds, which bounds its minimum. */
const partCounts = computed<Record<number, number>>(() => {
  const counts: Record<number, number> = {}
  for (const part of detail.value?.parts ?? []) counts[part.setId] = (counts[part.setId] ?? 0) + 1
  return counts
})

/**
 * The event group this form created, once it did. The settings, documents, share and files are saved
 * after the group itself; where one of those is refused, the group already exists, and saving again has
 * to change it rather than create a second one.
 */
const createdEventGroupId = ref<number | null>(null)

/** The files section, which keeps the files added before the event group existed until it is created. */
const filesSection = ref<InstanceType<typeof EventGroupFilesSection> | null>(null)

/**
 * Saves the event group, then its settings, documents and share. A new event group is shared in the
 * same save, the way a new appointment is; one that is not shared sends nothing about sharing, since
 * there is nothing to take away. The template's files go last, followed by the files added before the
 * group existed, and the form moves to the saved group.
 */
async function save() {
  saving.value = true
  saveFailure.value = null
  try {
    const storedId = eventGroupId.value ?? createdEventGroupId.value
    let savedId: number
    if (storedId == null) {
      startedFrom.value = feePart.value
      savedId = (await editor.createEventGroup(startingAppointment.value?.id ?? null)).eventGroup.id
      createdEventGroupId.value = savedId
      startingAppointment.value = null
    } else {
      await editor.updateEventGroup(storedId)
      savedId = storedId
    }
    if (startedFrom.value) await fee.askOn(startedFrom.value.eventId, startedFrom.value.date)
    await editor.writeSettings(savedId, storedId != null)
    if (eventGroupId.value != null) return
    const fromTemplateFiles = new Set(fromTemplate.files.value.map(file => file.fileId))
    reportGoneFiles(await fromTemplate.attachFiles(savedId))
    await filesSection.value?.attachPendingTo(savedId, fromTemplateFiles)
    showToast(t('eventGroups.saved'), 'success')
    await router.replace({name: 'event-group-edit', params: {eventGroupId: savedId}})
  } catch (e) {
    saveFailure.value = describeFailure(e, t)
    throw e
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <ViewContent
      :title="eventGroupId == null ? t('pages.event-group-new.title') : t('pages.event-group-edit.title')"
      :subtitle="eventGroupId == null ? t('pages.event-group-new.subtitle') : t('pages.event-group-edit.subtitle')"
  >
    <AsyncSection :loading="loading" :failure="failure">
      <div class="space-y-6">
        <StartingAppointmentNotice v-if="startingAppointment" :name="startingAppointment.name" @drop="dropStartingAppointment"/>
        <CreatedNotice/>

        <NeutralContainer sheet data-testid="event-group-form">
          <EventGroupTemplateStart v-if="eventGroupId == null" v-bind="fromTemplate.props.value" compact @apply="applyTemplate"/>

          <EventGroupAboutSection
              v-model:details="details" v-model:fields="fields" :event-group-id="eventGroupId" :settings="dateSettings"
              :members="members" :groups="groups" :group-members="groupMembers" :tags="tags"
          />

          <EventGroupSignUpFields v-model="details" v-model:withdrawal="withdrawalDeadline" :parts="detail?.parts ?? []" :time-zone="stationTimezone"/>

          <EventGroupSetsSection v-model="sets" :part-counts="partCounts" :stored-minimums="storedMinimums"/>

          <FormSection
              :title="t('eventGroups.audiences')" :summary="audienceSummary(registration, view, t)" :attention="!!saveFailure" data-testid="form-section-audience"
          >
            <EventGroupAudienceFields v-model:registration="registration" v-model:view="view" :groups="groups" :tags="tags"/>
          </FormSection>

          <EventGroupQuestionsCard v-model="questions" compact/>
          <FormSection v-if="keepsFinances && feePart" :title="t('formSections.fee')" data-testid="form-section-fee">
            <EventFeeSection v-model:pending="fee.pending.value" :event-id="eventGroupId == null ? null : feePart.eventId"
                             :date="feePart.date" :event-name="details.name ?? ''" embedded group :others="otherFeeDates"
                             :owner="eventGroupId == null ? null : {kind: 'group', id: eventGroupId}"/>
          </FormSection>
          <EventGroupFilesSection ref="filesSection" :event-group-id="eventGroupId" :requirements="requirements" compact/>
          <EventGroupShareCard :federation-share="federationShare" :can-federate="canFederate" :attention="!!saveFailure" compact/>

          <div class="space-y-3">
            <FailureAlert v-if="saveFailure" :failure="saveFailure"/>
            <ButtonRow pair align="end">
              <SecondaryButton :to="cancelTarget">{{ t('common.cancel') }}</SecondaryButton>
              <SaveButton :action="save" :disabled="saving" data-testid="event-group-save"/>
            </ButtonRow>
          </div>
        </NeutralContainer>

        <NeutralContainer class="space-y-3">
          <SectionHeader>{{ t('eventGroups.parts') }}</SectionHeader>
          <MutedText v-if="!detail" tag="p" size="sm">{{ t('eventGroups.saveFirst') }}</MutedText>
          <EventGroupPartsEditor v-else :detail="detail" :on-changed="refreshParts"/>
        </NeutralContainer>
      </div>
    </AsyncSection>
  </ViewContent>
</template>
