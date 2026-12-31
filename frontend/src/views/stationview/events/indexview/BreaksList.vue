/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import BreakCalendars from './BreakCalendars.vue'
import CalendarFileModal from './CalendarFileModal.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import EditButton from '@/components/button/EditButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import {events} from '@/api'
import {StationPermission, type BreakCalendar, type EventBreak} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useSession} from '@/composables/useSession'
import MutedText from '@/components/typography/MutedText.vue'
import {formatDate} from '@/util/format'

const {t} = useI18n()
const {hasPermission} = useSession()

/** Breaks are the station's own and are kept by whoever edits every appointment, not by the managers of a category. */
const editsBreaks = computed(() => hasPermission(StationPermission.EVENT_EDIT))

defineProps<{
  breaks: EventBreak[]
}>()

const emit = defineEmits<{
  add: []
  edit: [eventBreak: EventBreak]
  delete: [eventBreak: EventBreak]
  importHolidays: []
  /** Breaks were written here, so the page has to read them again. */
  changed: []
}>()

const showCalendarFile = ref(false)

const calendars = ref<BreakCalendar[]>([])
const hidden = ref<EventBreak[]>([])

const {failure: calendarsFailure, reload: reloadCalendars} = useAsyncLoader(async (isCurrent) => {
  if (!editsBreaks.value) return
  const read = await events.listBreakCalendars()
  if (!isCurrent()) return
  calendars.value = read.calendars
  hidden.value = read.hidden
})

const calendarNames = computed(() => new Map(calendars.value.map(calendar => [calendar.id, calendar.name])))

/** The calendar a break follows, or nothing for one the organisation wrote itself. */
function calendarOf(entry: EventBreak): string | undefined {
  return entry.calendarId == null ? undefined : calendarNames.value.get(entry.calendarId)
}

async function onChanged() {
  emit('changed')
  await reloadCalendars()
}

const {running: hiding, failure: hideFailure, run: hide} = useAsyncAction(async (entry: EventBreak) => {
  await events.setBreakHidden(entry.id, true)
  await onChanged()
})
</script>

<template>
  <NeutralContainer class="space-y-4">
    <div class="flex items-center justify-between flex-wrap gap-2">
      <SectionHeader>{{ t('events.breaks') }}</SectionHeader>
      <ButtonRow v-if="editsBreaks" align="end">
        <SecondaryButton :icon="['fas', 'download']" @click="emit('importHolidays')">
          {{ t('events.importHolidays') }}
        </SecondaryButton>
        <SecondaryButton :icon="['fas', 'upload']" data-testid="calendar-file-open" @click="showCalendarFile = true">
          {{ t('events.calendarFile.open') }}
        </SecondaryButton>
        <PrimaryButton :icon="['fas', 'plus']" @click="emit('add')">
          {{ t('events.addBreak') }}
        </PrimaryButton>
      </ButtonRow>
    </div>

    <FailureAlert :failure="calendarsFailure ?? hideFailure"/>
    <EmptyState v-if="breaks.length === 0" compact>{{ t('events.noBreaks') }}</EmptyState>

    <div class="space-y-2">
      <NeutralContainer v-for="br in breaks" :key="br.id" class="flex items-center justify-between flex-wrap gap-2" data-testid="break">
        <div>
          <span class="font-medium">{{ br.name }}</span>
          <MutedText size="sm" class="ml-2">{{ formatDate(br.startDate) }} – {{ formatDate(br.endDate) }}</MutedText>
          <MutedText v-if="calendarOf(br)" size="sm" class="ml-2">{{ calendarOf(br) }}</MutedText>
        </div>
        <div v-if="editsBreaks" class="flex items-center gap-2">
          <IconButton
              v-if="br.calendarId != null"
              :icon="['fas', 'eye-slash']"
              :label="t('events.breakCalendars.hide')"
              :disabled="hiding"
              @click="hide(br)"
          />
          <template v-else>
            <EditButton @click="emit('edit', br)"/>
            <DeleteButton @click="emit('delete', br)"/>
          </template>
        </div>
      </NeutralContainer>
    </div>

    <template v-if="editsBreaks">
      <BreakCalendars :calendars="calendars" :hidden="hidden" @changed="onChanged"/>
      <CalendarFileModal v-model="showCalendarFile" :breaks="[...breaks, ...hidden]" @imported="emit('changed')"/>
    </template>
  </NeutralContainer>
</template>
