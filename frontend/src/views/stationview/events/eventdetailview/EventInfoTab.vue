/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import CommentSection from '@/components/comment/CommentSection.vue'
import NoteEditor from '@/components/comment/NoteEditor.vue'
import EventGeneralInfoPanel from './EventGeneralInfoPanel.vue'
import EventAttachmentsPanel from './EventAttachmentsPanel.vue'
import EventBudgetPanel from '@/components/finance/EventBudgetPanel.vue'
import EventFeePanel from './EventFeePanel.vue'
import DocumentsToBringPanel from './DocumentsToBringPanel.vue'
import {eventAttachmentReader} from './attachmentReaders'
import {isRecurringEvent} from '@/api/events'
import {eventCommentSource} from '@/api/comments'
import {
  StationModule,
  StationPermission,
  type AbsentMemberResponse,
  type AppointmentField,
  type EventBudget,
  type StationEvent,
} from '@/api/generated/schema'
import type {MemberLike} from '@/components/input/select/memberOption'
import {useSession} from '@/composables/useSession'

const props = defineProps<{
  event: StationEvent
  eventId: number
  fields: AppointmentField[]
  allMembers: MemberLike[]
  currentMemberId: number
  absentMembers: AbsentMemberResponse[]
  focusedDate: string | null
  /** The occurrence on screen, which is the one a question answered per date is answered for. */
  effectiveDate: string | null
  startFormatted: string
  endFormatted: string
  templateName: string
  canManageEvents: boolean
  canManageAttendance: boolean
  hasPermission: (perm: string) => boolean
}>()

const emit = defineEmits<{
  (e: 'field-updated', field: AppointmentField): void
}>()

const {t} = useI18n()

const commentSource = computed(() => eventCommentSource(props.eventId, props.focusedDate))
const attachmentReader = computed(() => eventAttachmentReader(props.eventId))

const {isModuleEnabled} = useSession()
const keepsDocuments = computed(() => isModuleEnabled(StationModule.DOCUMENTS))
const keepsFinances = computed(() => isModuleEnabled(StationModule.FINANCE))
/** The budget the appointment spends as its panel loaded it, handed to the fee panel so it is read once. */
const eventBudget = ref<EventBudget | null>(null)

function budgetLoaded(budget: EventBudget) {
  eventBudget.value = budget
}

/**
 * Whoever writes the event, which is more than whoever runs it.
 *
 * <p>What decides where the attendance is taken is a setting rather than a piece of information
 * about the appointment, so it is shown to the people who set it and to nobody else.
 */
const canEditEvent = computed(() => props.canManageEvents || props.hasPermission(StationPermission.EVENT_EDIT))
</script>

<template>
  <div class="space-y-6">
    <EventGeneralInfoPanel
        :event="event"
        :event-id="eventId"
        :fields="fields"
        :all-members="allMembers"
        :current-member-id="currentMemberId"
        :start-formatted="startFormatted"
        :end-formatted="endFormatted"
        :template-name="templateName"
        :can-edit-event="canEditEvent"
        :effective-date="effectiveDate"
        @field-updated="(f) => emit('field-updated', f)"
    />

    <EventAttachmentsPanel :reader="attachmentReader"/>

    <DocumentsToBringPanel v-if="keepsDocuments && effectiveDate" :event-id="eventId" :date="effectiveDate"/>

    <EventBudgetPanel v-if="keepsFinances" :owner="{kind: 'event', id: eventId}" :on-loaded="budgetLoaded"/>
    <EventFeePanel v-if="keepsFinances && effectiveDate" :event-id="eventId" :date="effectiveDate" :event-name="event.name"
                   :can-edit-event="canEditEvent" :budget="eventBudget"/>

    <NeutralContainer v-if="isRecurringEvent(event.eventType) && (canManageEvents || canManageAttendance)" class="space-y-3">
      <SubHeader>{{ t('eventDetail.absentMembers') }}</SubHeader>
      <div v-if="absentMembers.length > 0" class="flex flex-wrap gap-2">
        <ErrorBadge v-for="m in absentMembers" :key="m.memberId">{{ m.memberName }}<span v-if="m.reason" class="ml-1 opacity-75">– {{ m.reason }}</span></ErrorBadge>
      </div>
      <p v-else class="text-sm text-(--text-muted)">{{ t('eventDetail.noAbsences') }}</p>
    </NeutralContainer>

    <NeutralContainer v-if="hasPermission(StationPermission.EVENT_EDIT)">
      <NoteEditor entity-type="EVENT" :entity-id="eventId"/>
    </NeutralContainer>

    <NeutralContainer>
      <CommentSection :source="commentSource"/>
    </NeutralContainer>
  </div>
</template>
