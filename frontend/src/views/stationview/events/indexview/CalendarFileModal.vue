/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FileUploadButton from '@/components/button/FileUploadButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {events} from '@/api'
import type {CalendarBreak, CalendarBreaks, EventBreak} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {formatDate} from '@/util/format'

/** Takes breaks over from a calendar file once, after choosing which of its entries. */
const props = defineProps<{
  breaks: EventBreak[]
}>()

const open = defineModel<boolean>({required: true})

const emit = defineEmits<{
  imported: []
}>()

const {t} = useI18n()

const found = ref<CalendarBreaks | null>(null)
const chosen = ref<Set<string>>(new Set())

const toWrite = computed(() => found.value?.entries.filter(entry => chosen.value.has(entry.uid)) ?? [])

/** What was written since the dialog opened, which the page does not know about yet. */
const written = ref<CalendarBreak[]>([])

/**
 * Lets the page read its breaks again. That happens only once the dialog is closed and nothing is being
 * written any more: reading them takes the page away for a moment, and the dialog with it, which would
 * hide why the rest was not written.
 */
function handOver() {
  if (written.value.length > 0) emit('imported')
  written.value = []
}

/** Set by closing the dialog, so a write under way ends there even where the dialog is opened again. */
const stopped = ref(false)

watch(open, (shown) => {
  if (!shown) stopped.value = true
  found.value = null
  clearReadError()
  clearWriteError()
  if (!shown && !writing.value) handOver()
})

/** Whether the organisation already has this break, which is then not offered a second time. */
function isPresent(entry: CalendarBreak): boolean {
  return [...props.breaks, ...written.value].some(existing => existing.name === entry.name
      && existing.startDate === entry.startDate && existing.endDate === entry.endDate)
}

function choose(uid: string, taken: boolean) {
  const next = new Set(chosen.value)
  if (taken) next.add(uid)
  else next.delete(uid)
  chosen.value = next
}

const {
  running: reading, failure: readFailure, run: read, clearError: clearReadError,
} = useAsyncAction(async (file: File) => {
  found.value = null
  clearWriteError()
  const calendar = await events.readCalendarFile(file)
  if (!open.value) return
  chosen.value = new Set(calendar.entries.filter(entry => !isPresent(entry)).map(entry => entry.uid))
  found.value = calendar
})

/**
 * Writes the chosen breaks one by one. Those written before a failure lose their tick, so a second try
 * continues, and closing the dialog stops before the next one.
 */
const {
  running: writing, failure: writeFailure, run: write, clearError: clearWriteError,
} = useAsyncAction(async () => {
  stopped.value = false
  try {
    for (const entry of toWrite.value) {
      if (stopped.value) return
      const {name, startDate, endDate} = entry
      await events.createBreak({name, startDate, endDate})
      written.value = [...written.value, entry]
      choose(entry.uid, false)
    }
  } finally {
    if (stopped.value) handOver()
  }
  if (stopped.value) return
  handOver()
  open.value = false
})
</script>

<template>
  <Modal v-model="open">
    <div class="space-y-4">
      <SubHeader>{{ t('events.calendarFile.title') }}</SubHeader>
      <MutedText tag="p" size="sm">{{ t('events.calendarFile.hint') }}</MutedText>

      <FileUploadButton accept=".ics,text/calendar" :disabled="reading || writing" @select="read">
        {{ t('events.calendarFile.choose') }}
      </FileUploadButton>

      <template v-if="found">
        <MutedText v-if="found.entries.length === 0" tag="p" size="sm">{{ t('events.calendarFile.empty') }}</MutedText>
        <ul class="max-h-80 space-y-1 overflow-y-auto">
          <li v-for="entry in found.entries" :key="entry.uid" data-testid="calendar-file-entry">
            <label class="flex items-center gap-2 text-sm">
              <CheckboxInput
                  :model-value="chosen.has(entry.uid)"
                  :disabled="isPresent(entry)"
                  @update:model-value="choose(entry.uid, $event)"
              />
              <span>{{ entry.name }}</span>
              <MutedText size="sm">{{ formatDate(entry.startDate) }} - {{ formatDate(entry.endDate) }}</MutedText>
              <MutedText v-if="isPresent(entry)" size="sm">{{ t('events.calendarFile.present') }}</MutedText>
            </label>
          </li>
        </ul>
        <MutedText v-if="found.leftOut > 0" tag="p" size="sm">
          {{ t('events.calendarFile.leftOut', {count: found.leftOut}) }}
        </MutedText>
      </template>

      <FailureAlert :failure="readFailure ?? writeFailure"/>

      <ButtonRow pair align="end">
        <SecondaryButton @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="writing || toWrite.length === 0" data-testid="calendar-file-import" @click="write">
          {{ t('events.calendarFile.submit', {count: toWrite.length}) }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
