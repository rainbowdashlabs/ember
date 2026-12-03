/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRoute} from 'vue-router'
import {quiz, stationMembers} from '@/api'
import type {MemberWithName, PaperEntry} from '@/api/generated/schema'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import PaperSheetHeader from './paperentryview/PaperSheetHeader.vue'
import PaperSheetStatus from './paperentryview/PaperSheetStatus.vue'
import PaperEntryForm from './paperentryview/PaperEntryForm.vue'
import {printedForAttempt} from './paperentryview/paperEntry'

/**
 * Entering what a person wrote on a returned paper sheet, found by the code printed on it. A sheet
 * already entered leads to its attempt, as does one printed for somebody who already has an attempt,
 * and a voided one takes nothing; every other sheet shows its questions as printed, and a blank one
 * also asks who wrote it.
 */
const {t} = useI18n()
const route = useRoute()

const code = computed(() => String(route.params.code ?? ''))
const sheet = ref<PaperEntry | null>(null)
const members = ref<MemberWithName[]>([])

/** The sheet's code at the head of the page once it is loaded, the page's name while it loads. */
const pageTitle = computed(() => sheet.value
    ? t('pages.quiz-paper-entry.titleNamed', {code: sheet.value.code})
    : t('pages.quiz-paper-entry.title'))

const takesAnswers = computed(() => sheet.value !== null && !sheet.value.voided && sheet.value.attemptId === null
    && printedForAttempt(sheet.value) === null)

const {loading, failure, reload} = useAsyncLoader(async isCurrent => {
  const loaded = await quiz.getPaperSheet(code.value)
  const people = loaded.memberId === null && !loaded.voided && loaded.attemptId === null
      ? await stationMembers.listMembers()
      : []
  if (!isCurrent()) return
  sheet.value = loaded
  members.value = people
})

watch(code, () => reload())
</script>

<template>
  <ViewContent :title="pageTitle" :subtitle="t('pages.quiz-paper-entry.subtitle')">
    <div class="space-y-6">
      <Spinner v-if="loading" size="lg"/>
      <FailureAlert :failure="failure"/>
      <template v-if="!loading && sheet">
        <PaperSheetHeader :sheet="sheet"/>
        <PaperEntryForm v-if="takesAnswers" :key="sheet.code" :sheet="sheet" :members="members"/>
        <PaperSheetStatus v-else :sheet="sheet"/>
        <SecondaryButton :icon="['fas', 'arrow-left']" :to="{name: 'quiz-test-detail', params: {id: sheet.testId}}">
          {{ t('quiz.paperEntry.backToTest') }}
        </SecondaryButton>
      </template>
    </div>
  </ViewContent>
</template>
