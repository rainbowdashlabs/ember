/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import type {PracticalNote} from '@/api/generated/schema'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import InfoContainer from '@/components/container/InfoContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDate} from '@/util/format'

/**
 * Where the person who handed in a test goes for its practical part: the run and its day, and for each
 * station the examiners to report to, with whether the practical part is done. A test without a
 * practical part shows nothing here.
 */
const props = defineProps<{
  /** The test whose note is read; left out where the note comes along with the attempt. */
  testId?: number
  /** The member in the reader's care the test was written for; the reader where left out. */
  memberId?: number | null
  /** The note as it came along with the attempt; read by the test where left out. */
  given?: PracticalNote | null
}>()

const {t} = useI18n()
const note = ref<PracticalNote | null>(null)

const {failure} = useAsyncLoader(async isCurrent => {
  if (props.given !== undefined || props.testId === undefined) {
    note.value = props.given ?? null
    return
  }
  const loaded = await quiz.getPracticalNote(props.testId, props.memberId)
  if (isCurrent()) note.value = loaded
})
</script>

<template>
  <div v-if="failure || note" class="space-y-2">
    <FailureAlert :failure="failure"/>
    <InfoContainer v-if="note" class="space-y-3 text-left" data-testid="practical-note">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <SubHeader>{{ t('quiz.practical.noteTitle', {run: note.run, date: formatDate(note.date)}) }}</SubHeader>
        <SuccessBadge v-if="note.complete">{{ t('quiz.practical.complete') }}</SuccessBadge>
        <InfoBadge v-else>{{ t('quiz.practical.open') }}</InfoBadge>
      </div>
      <ul v-if="note.stops.length > 0" class="space-y-1 text-sm">
        <li v-for="stop in note.stops" :key="stop.section">
          <strong>{{ stop.section }}</strong>:
          <template v-if="stop.examiners.length > 0">{{ t('quiz.practical.reportTo', {names: stop.examiners.join(', ')}) }}</template>
          <template v-else>{{ t('quiz.practical.noExaminer') }}</template>
        </li>
      </ul>
    </InfoContainer>
  </div>
</template>
