/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import Alert from '@/components/feedback/Alert.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import CalendarSubscribeModal from './CalendarSubscribeModal.vue'
import {events} from '@/api'
import type {BreakCalendar, EventBreak} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {formatDate, formatDateTime} from '@/util/format'

/** The calendars the breaks of an organisation follow, how fetching them went, and which of their breaks are hidden. */
defineProps<{
  calendars: BreakCalendar[]
  hidden: EventBreak[]
}>()

const emit = defineEmits<{
  /** Breaks came, went or came back, so the page has to read them again. */
  changed: []
}>()

const {t} = useI18n()

const showSubscribe = ref(false)
const keepBreaks = ref(false)

const {
  show: showRemove, target: removing, requestDelete, confirm: confirmRemove, failure: removeFailure,
} = useConfirmDelete<BreakCalendar>({
  onDelete: calendar => events.removeBreakCalendar(calendar.id, keepBreaks.value),
  onSuccess: () => emit('changed'),
})

function askRemove(calendar: BreakCalendar) {
  keepBreaks.value = false
  requestDelete(calendar)
}

const {running: restoring, failure: restoreFailure, run: restore} = useAsyncAction(async (entry: EventBreak) => {
  await events.setBreakHidden(entry.id, false)
  emit('changed')
})
</script>

<template>
  <div class="space-y-2">
    <div class="flex items-center justify-between flex-wrap gap-2">
      <SubHeader>{{ t('events.breakCalendars.title') }}</SubHeader>
      <SecondaryButton
          :icon="['fas', 'calendar-plus']"
          data-testid="break-calendar-open"
          @click="showSubscribe = true"
      >
        {{ t('events.breakCalendars.subscribe') }}
      </SecondaryButton>
    </div>

    <FailureAlert :failure="removeFailure ?? restoreFailure"/>

    <NeutralContainer v-for="calendar in calendars" :key="calendar.id" class="space-y-2" data-testid="break-calendar">
      <div class="flex items-center justify-between gap-2">
        <div class="min-w-0">
          <div class="font-medium">{{ calendar.name }}</div>
          <MutedText tag="div" size="sm" class="truncate">{{ calendar.address }}</MutedText>
          <MutedText v-if="calendar.lastSuccessAt" tag="div" size="sm">
            {{ t('events.breakCalendars.lastSuccess', {when: formatDateTime(calendar.lastSuccessAt)}) }}
          </MutedText>
        </div>
        <DeleteButton :label="t('events.breakCalendars.remove')" @click="askRemove(calendar)"/>
      </div>
      <Alert v-if="calendar.failure" variant="info">
        {{ t(`events.breakCalendars.failure.${calendar.failure}`) }}
        {{ t('events.breakCalendars.failureKept') }}
      </Alert>
    </NeutralContainer>

    <template v-if="hidden.length > 0">
      <MutedText tag="p" size="sm">{{ t('events.breakCalendars.hidden') }}</MutedText>
      <div
          v-for="entry in hidden"
          :key="entry.id"
          class="flex items-center justify-between gap-2 px-2"
          data-testid="hidden-break"
      >
        <MutedText size="sm">{{ entry.name }} · {{ formatDate(entry.startDate) }} - {{ formatDate(entry.endDate) }}</MutedText>
        <IconButton
            :icon="['fas', 'eye']"
            :label="t('events.breakCalendars.restore')"
            :disabled="restoring"
            @click="restore(entry)"
        />
      </div>
    </template>

    <CalendarSubscribeModal v-model="showSubscribe" @subscribed="emit('changed')"/>
    <ConfirmDeleteModal
        v-model="showRemove"
        :message="t('events.breakCalendars.removeConfirm', {name: removing?.name})"
        :confirm-label="t('events.breakCalendars.remove')"
        confirm-test-id="break-calendar-remove-confirm"
        @confirm="confirmRemove"
    >
      <ToggleSetting
          v-model="keepBreaks"
          :label="t('events.breakCalendars.keep')"
          :hint="t('events.breakCalendars.keepHint')"
      />
    </ConfirmDeleteModal>
  </div>
</template>
