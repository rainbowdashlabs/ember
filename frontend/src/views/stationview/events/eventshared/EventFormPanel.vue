/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import FormSection from '@/components/container/FormSection.vue'
import {audienceSummary, fieldsSummary, sheetNameOf, turnoutSummary} from './sectionSummaries'
import AudienceRestrictions from './AudienceRestrictions.vue'
import type {RestrictionSelection} from '@/api/types'
import {isRecurringEvent} from '@/api/events'
import {
    EventType,
    type QueueOrder,
    type AttendanceTemplate,
    type AttendanceTemplateField,
    type EventCategory,
    type EventFieldEntry,
    type MemberGroup,
    type RegistrationDeadline,
    type UserTag,
} from '@/api/generated/schema'
import type {MemberLike} from '@/components/input/select/memberOption'
import EventNameField from './form/EventNameField.vue'
import EventDescriptionField from './form/EventDescriptionField.vue'
import EventScheduleFields from './form/EventScheduleFields.vue'
import EventCategoryField from './form/EventCategoryField.vue'
import EventSignUpFields from './form/EventSignUpFields.vue'
import EventTurnoutFields from './form/EventTurnoutFields.vue'
import EventSheetFields from './form/EventSheetFields.vue'
import {nextStartOf} from './form/nextStart'

/**
 * The appointment form: name, schedule, category and description, sign-up, the minimum, the sheet and
 * fields, and the audiences. Each part is a section component of its own, which the creation wizard
 * mounts one step at a time, so the form and the wizard ask the same.
 */
const props = defineProps<{
  categories: EventCategory[]
  templates: AttendanceTemplate[]
  attendanceFields?: AttendanceTemplateField[]
  groups?: MemberGroup[]
  tags?: UserTag[]
  showSchedule?: boolean
  showValue?: boolean
  allMembers?: MemberLike[]
  groupMembers?: Map<number, MemberLike[]>
  tagMembers?: Map<number, MemberLike[]>
  /**
   * Whether the appointment is a part of an event group. The event group decides its sign-up and its
   * audiences, and it stays a one-time appointment, so those settings are left out here.
   */
  eventGroupPart?: boolean
  /** Whether questions are asked, which are answered when signing up, so sign-up stays on. */
  signUpHeld?: boolean
  /**
   * The settings the event group hands down to a part, where it does: the inherited settings card
   * shows them, so the form leaves out its own control until the part overrides the setting.
   */
  followsGroup?: {category: boolean; template: boolean}
  /** Whether the fields stand open from the start, where defining them is what the page is for. */
  openFields?: boolean
  /** The folded sections that hold something the reader has to see now, by key, which opens them. */
  attention?: readonly string[]
  /** The station's time zone, which the deadline of the next date is worked out on. */
  timeZone?: string | null
}>()

const name = defineModel<string>('name', {required: true})
const description = defineModel<string>('description', {required: true})
const categoryId = defineModel<string>('categoryId', {required: true})
const templateId = defineModel<string>('templateId', {required: true})
const fields = defineModel<EventFieldEntry[]>('fields', {required: true})

const eventType = defineModel<string>('eventType')
const dayOfWeek = defineModel<string>('dayOfWeek')
const startTime = defineModel<string>('startTime')
const endTime = defineModel<string>('endTime')
const repeatUntil = defineModel<string>('repeatUntil')
const repeatCount = defineModel<number>('repeatCount')

const requiresRegistration = defineModel<boolean>('requiresRegistration')
const requiresConfirmation = defineModel<boolean>('requiresConfirmation')
const registrationDeadline = defineModel<RegistrationDeadline>('registrationDeadline')
const withdrawalDeadline = defineModel<RegistrationDeadline>('withdrawalDeadline')
const registrationLimit = defineModel<number>('registrationLimit')
const queueOrder = defineModel<QueueOrder>('queueOrder')
const minRegistrations = defineModel<number>('minRegistrations')
const thresholdDays = defineModel<number>('thresholdDays')

const restriction = defineModel<RestrictionSelection>('restriction', {required: true})
const viewRestriction = defineModel<RestrictionSelection>('viewRestriction', {required: true})

/** Whether the appointment repeats, in any rhythm. */
const recurring = computed(() => eventType.value !== undefined && eventType.value !== EventType.ONE_TIME)

const nextStart = computed(() => nextStartOf(startTime.value, eventType.value, dayOfWeek.value, props.timeZone))

const {t} = useI18n()

const fieldsOpen = ref(props.openFields ?? false)

/** Whether the category is chosen here, which a part leaves to its event group until it overrides it. */
const showsCategory = computed(() => !props.followsGroup?.category || categoryId.value !== '')

/** Whether the attendance template is chosen here, on the same terms as the category. */
const showsTemplate = computed(() => !props.followsGroup?.template || templateId.value !== '')

/** The name of the attendance template chosen here, empty for none. */
const sheetName = computed(() => sheetNameOf(props.templates, templateId.value))
</script>

<template>
  <div class="space-y-4">
    <EventNameField v-model="name"/>

    <EventScheduleFields
        v-if="showSchedule && eventType !== undefined && startTime !== undefined && endTime !== undefined"
        v-model:day-of-week="dayOfWeek"
        v-model:end-time="endTime"
        v-model:event-type="eventType"
        v-model:repeat-count="repeatCount"
        v-model:repeat-until="repeatUntil"
        v-model:start-time="startTime"
        :event-group-part="eventGroupPart"
    />

    <EventCategoryField v-if="showsCategory" v-model="categoryId" :categories="categories"/>

    <EventDescriptionField v-model="description"/>

    <template v-if="requiresRegistration !== undefined && requiresConfirmation !== undefined && !eventGroupPart">
      <hr class="border-(--border)"/>
      <SubHeader>{{ t('events.registration') }}</SubHeader>
      <EventSignUpFields
          v-model:queue-order="queueOrder"
          v-model:registration-deadline="registrationDeadline"
          v-model:withdrawal-deadline="withdrawalDeadline"
          v-model:registration-limit="registrationLimit"
          v-model:requires-confirmation="requiresConfirmation"
          v-model:requires-registration="requiresRegistration"
          :next-start="nextStart"
          :recurring="recurring"
          :sign-up-held="signUpHeld"
          :time-zone="timeZone"
      />
    </template>

    <FormSection
        v-if="requiresRegistration !== undefined && !eventGroupPart && requiresRegistration"
        :title="t('formSections.turnoutMinimum')"
        :summary="turnoutSummary(minRegistrations, thresholdDays, t)"
        data-testid="form-section-turnout"
    >
      <EventTurnoutFields v-model:min-registrations="minRegistrations" v-model:threshold-days="thresholdDays"/>
    </FormSection>

    <FormSection
        v-model:open="fieldsOpen"
        :title="t('formSections.fields')"
        :summary="fieldsSummary(sheetName, fields.length, t, !!followsGroup?.template)"
        :attention="attention?.includes('fields')"
        data-testid="form-section-fields"
    >
      <EventSheetFields
          v-model:fields="fields"
          v-model:template-id="templateId"
          :all-members="allMembers"
          :attendance-fields="attendanceFields"
          :group-members="groupMembers"
          :groups="groups"
          :recurring="isRecurringEvent(eventType)"
          :show-value="showValue"
          :shows-template="showsTemplate"
          :tag-members="tagMembers"
          :tags="tags"
          :templates="templates"
      />

      <slot name="after-fields"/>
    </FormSection>

    <slot name="sections"/>

    <FormSection
        v-if="groups && tags && !eventGroupPart"
        :title="t('formSections.audience')"
        :summary="audienceSummary(restriction, viewRestriction, t)"
        :attention="attention?.includes('audience')"
        data-testid="form-section-audience"
    >
      <AudienceRestrictions v-model:registration="restriction" v-model:visibility="viewRestriction" :groups="groups" :tags="tags"/>
    </FormSection>
  </div>
</template>
