/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, reactive, ref, watch} from 'vue'
import {until} from '@vueuse/core'
import {useI18n} from 'vue-i18n'
import {useRoute, useRouter} from 'vue-router'
import {reportCaughtError} from '@/util/devErrorReporter'
import ViewContent from '@/components/layout/ViewContent.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import TemplateEditBody from './templateeditview/TemplateEditBody.vue'
import DocumentRequirementsEditor from './eventshared/DocumentRequirementsEditor.vue'
import {useDocumentRequirements} from './eventshared/useDocumentRequirements'
import TemplateCarriedCards from './templateeditview/TemplateCarriedCards.vue'
import {useAttachments} from '@/components/attachments/useAttachments'
import {useEventFieldDefaults} from './eventeditview/useEventFieldDefaults'
import {useEventFederationShare} from './eventeditview/useEventFederationShare'
import {templateAttachmentPort, templateFederationPort, templateFieldDefaultsPort} from './eventeditview/eventOwnerPorts'
import {emptyRestriction, toRestriction} from '@/components/input/restriction'
import type {RestrictionSelection} from '@/api/types'
import {
    QueueOrder,
    StationPermission,
    type AttendanceTemplate,
    type AttendanceTemplateField,
    type EventCategory,
    type EventFieldEntry,
    type MemberGroup,
    type RegistrationDeadline,
    type RegistrationFieldDefinition,
    type TemplateDetailResponse,
    type UserTag,
} from '@/api/generated/schema'
import {attendance, events, memberGroups as memberGroupsApi, userTags as userTagsApi} from '@/api'
import {eventTypeNamed} from './eventeditview/eventFormState'
import {modelBindings} from './eventeditview/modelBindings'
import {deadlineRuleOf, noDeadline} from './eventshared/registrationDeadline'
import {asSaved, namedEntries} from './eventshared/eventQuestions'
import {useSession} from '@/composables/useSession'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {describeFailure} from '@/util/failure'

const {t} = useI18n()
const route = useRoute()
const router = useRouter()
const {loaded, hasPermission, sessionInfo} = useSession()

const templateId = computed(() => Number(route.params.id))
const stationUid = computed(() => sessionInfo.value?.stationId ?? '')
const canFederate = computed(() => hasPermission(StationPermission.EVENTS_FEDERATE))
const documentRequirements = useDocumentRequirements()
const attachments = useAttachments(() => templateAttachmentPort(templateId.value), t)
const fieldDefaults = useEventFieldDefaults()
const federationShare = useEventFederationShare(canFederate)

const categories = ref<EventCategory[]>([])
const attendanceTemplates = ref<AttendanceTemplate[]>([])
const attendanceFields = ref<AttendanceTemplateField[]>([])

/**
 * The fields of the attendance sheet this template names, and of no other.
 *
 * <p>What a question of the template may be tied to. Every sheet of the station used to be offered
 * at once, and two sheets that both carry a field called "Ausbilder Anfänger" were indistinguishable
 * in the list, so a template could end up tied to a sheet it does not use. The answer then goes to a
 * sheet nobody opens.
 */
const sheetFields = computed(() => attendanceFields.value
    .filter(field => String(field.templateId) === attendanceTemplateId.value))
/**
 * The fields of the template's sheet that still need a starting value. A field one of the template's
 * own questions answers is filled by that answer, so it is not offered a second source here, the
 * same as in the appointment editor.
 */
const prefillableFields = computed(() => {
  const answered = new Set(fields.value.map(field => field.attendanceFieldId).filter(id => id != null))
  return sheetFields.value.filter(field => !answered.has(field.id))
})

const groups = ref<MemberGroup[]>([])
const tags = ref<UserTag[]>([])

const name = ref('')
/**
 * The settings the template hands an appointment that the body edits one by one, bound to it as
 * one bag of models.
 */
const settings = reactive({
  title: '',
  description: '',
  categoryId: '',
  eventType: '',
  requiresRegistration: false,
  requiresConfirmation: false,
  registrationLimit: undefined as number | undefined,
  queueOrder: QueueOrder.TIME as QueueOrder,
  registrationDeadline: noDeadline() as RegistrationDeadline,
  withdrawalDeadline: noDeadline() as RegistrationDeadline,
  minRegistrations: undefined as number | undefined,
  thresholdDays: undefined as number | undefined,
})
const settingsModel = modelBindings(settings)
const attendanceTemplateId = ref('')
const fields = ref<EventFieldEntry[]>([])
const registrationFields = ref<RegistrationFieldDefinition[]>([])
const reminderDays = ref<number[]>([])
const restriction = ref<RestrictionSelection>(emptyRestriction())
const viewRestriction = ref<RestrictionSelection>(emptyRestriction())

watch(sheetFields, sheet => fieldDefaults.keepOnly(sheet.map(field => field.id)))

/**
 * What the template was called when the editor opened, which is what the head of the page shows
 * while it is being changed. The field itself is not read, so the tab does not rewrite itself on
 * every keystroke.
 */
const openedName = ref('')

const pageTitle = computed(() => (openedName.value
    ? t('pages.event-template-edit.titleNamed', {name: openedName.value})
    : t('pages.event-template-edit.title')))

function seedForm(detail: TemplateDetailResponse) {
  const tpl = detail.template
  name.value = tpl.name
  openedName.value = tpl.name
  settings.title = tpl.title ?? ''
  settings.description = tpl.description ?? ''
  settings.categoryId = tpl.categoryId ? String(tpl.categoryId) : ''
  settings.eventType = tpl.eventType ?? ''
  settings.requiresRegistration = tpl.requiresRegistration ?? false
  settings.requiresConfirmation = tpl.requiresConfirmation ?? false
  settings.registrationLimit = tpl.registrationLimit ?? undefined
  settings.queueOrder = tpl.queueOrder ?? QueueOrder.TIME
  settings.registrationDeadline = deadlineRuleOf(tpl.registrationDeadline)
  settings.minRegistrations = tpl.minRegistrations ?? undefined
  settings.thresholdDays = tpl.thresholdDays ?? undefined
  attendanceTemplateId.value = tpl.attendanceTemplateId ? String(tpl.attendanceTemplateId) : ''
  reminderDays.value = detail.reminderDays ?? []
  restriction.value = toRestriction(detail.restriction?.register)
  viewRestriction.value = toRestriction(detail.restriction?.view)
  fields.value = detail.fields.map(f => ({
    name: f.name,
    fieldType: f.fieldType,
    config: f.config,
    value: f.defaultValue ?? '',
    overview: f.overview,
    attendanceFieldId: f.attendanceFieldId,
    isPublic: f.isPublic,
  }))
  registrationFields.value = detail.registrationFields.map(f => ({
    name: f.name,
    fieldType: f.fieldType,
    config: f.config,
    overview: f.overview,
  }))
}

/**
 * Whether the editor could not be filled. The form is not shown then, since saving a form filled only
 * in part would replace what the template holds with what is missing.
 */
const loadFailed = ref(false)

/** Fills the editor once the session is there, since the choices it offers depend on the station. */
const {loading, failure} = useAsyncLoader(async () => {
  await until(loaded).toBe(true)
  loadFailed.value = false
  try {
    const [detail, cats, attTpls, memberGroups, userTags] = await Promise.all([
      events.getTemplate(templateId.value),
      events.listCategories(),
      attendance.listTemplates(),
      memberGroupsApi.listGroups(),
      userTagsApi.listChoosableTags(),
    ])
    categories.value = cats
    attendanceTemplates.value = attTpls
    groups.value = memberGroups
    tags.value = userTags

    const fieldResults = await Promise.all(attTpls.map(t => attendance.listTemplateFields(t.id)))
    attendanceFields.value = fieldResults.flat()
    await Promise.all([
      documentRequirements.load({kind: 'event-templates', id: templateId.value}),
      fieldDefaults.load(templateFieldDefaultsPort(templateId.value)),
      federationShare.load(templateFederationPort(templateId.value)),
      attachments.load(),
    ])

    seedForm(detail)
    settings.withdrawalDeadline = deadlineRuleOf((await events.getWithdrawalDeadline({kind: 'template', id: templateId.value})).rule)
  } catch (e) {
    loadFailed.value = true
    reportCaughtError(e, 'TemplateEditView.loadData')
    throw e
  }
})

async function save() {
  failure.value = null
  try {
    await events.updateTemplate(templateId.value, {
      name: name.value,
      title: settings.title || null,
      description: settings.description || null,
      categoryId: settings.categoryId ? Number(settings.categoryId) : null,
      eventType: eventTypeNamed(settings.eventType) ?? null,
      requiresRegistration: settings.requiresRegistration || null,
      requiresConfirmation: settings.requiresConfirmation || null,
      registrationLimit: settings.registrationLimit ?? null,
      queueOrder: settings.queueOrder,
      registrationDeadline: settings.registrationDeadline,
      minRegistrations: settings.minRegistrations ?? null,
      thresholdDays: settings.minRegistrations ? settings.thresholdDays ?? null : null,
      attendanceTemplateId: attendanceTemplateId.value ? Number(attendanceTemplateId.value) : null,
    })
    await fieldDefaults.save(templateFieldDefaultsPort(templateId.value), true)
    await federationShare.save(templateFederationPort(templateId.value))
    await events.setTemplateReminders(templateId.value, reminderDays.value)
    await events.setWithdrawalDeadline({kind: 'template', id: templateId.value},
        settings.requiresRegistration ? settings.withdrawalDeadline : noDeadline())
    await events.setTemplateRestrictions(templateId.value, {
      register: restriction.value,
      view: viewRestriction.value,
    })
    await events.setTemplateFields(templateId.value, {
      fields: fields.value.map(asSaved).map((f, i) => ({
        name: f.name,
        fieldType: f.fieldType,
        config: f.config,
        position: i,
        overview: f.overview ?? false,
        isPublic: f.isPublic ?? false,
        attendanceFieldId: f.attendanceFieldId,
        defaultValue: f.value?.trim() ? f.value : null,
      })),
    })
    await events.setTemplateRegistrationFields(
        templateId.value,
        namedEntries(registrationFields.value),
    )
    await documentRequirements.save({kind: 'event-templates', id: templateId.value})
  } catch (e) {
    reportCaughtError(e, 'TemplateEditView.save')
    failure.value = describeFailure(e, t)
    throw e
  }
}
</script>

<template>
  <ViewContent
      :title="pageTitle"
      :subtitle="t('pages.event-template-edit.subtitle')"
  >
    <div class="space-y-6">
      <div class="flex items-center gap-2">
        <SecondaryButton :icon="['fas', 'arrow-left']" @click="router.push({name: 'event-templates'})"/>
        <SectionHeader>{{ t('eventTemplates.edit') }}</SectionHeader>
      </div>

      <Spinner v-if="loading" size="lg"/>
      <FailureAlert :failure="failure"/>

      <TemplateEditBody
          v-if="!loading && !loadFailed"
          v-model:name="name"
          v-bind="settingsModel.props.value"
          v-model:attendance-template-id="attendanceTemplateId"
          v-model:restriction="restriction"
          v-model:view-restriction="viewRestriction"
          v-model:reminder-days="reminderDays"
          v-model:fields="fields"
          v-model:registration-fields="registrationFields"
          :categories="categories"
          :attendance-templates="attendanceTemplates"
          :sheet-fields="sheetFields"
          :groups="groups"
          :tags="tags"
          :save="save"
          v-on="settingsModel.handlers"
      >
        <TemplateCarriedCards
            :federation-share="federationShare"
            :field-defaults="fieldDefaults"
            :prefillable-fields="prefillableFields"
            :can-federate="canFederate"
            :attachments="attachments"
            :station-uid="stationUid"
            :document-count="documentRequirements.chosen.value.length"
        >
          <DocumentRequirementsEditor
              v-model="documentRequirements.chosen.value"
              :offered-count="documentRequirements.offeredCount.value"
              compact
          />
        </TemplateCarriedCards>
      </TemplateEditBody>
    </div>
  </ViewContent>
</template>
