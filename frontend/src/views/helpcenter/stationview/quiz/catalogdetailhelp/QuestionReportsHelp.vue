/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import InfoContainer from '@/components/container/InfoContainer.vue'
import Alert from '@/components/feedback/Alert.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import MutedText from '@/components/typography/MutedText.vue'

/** The notes on a question, from members and from an AI check, and how the AI writes a question again from them. */
const {t} = useI18n()

const notes = [
  {key: 'member', text: 'helpCenter.sample.quiz.ruleChanged', meta: 'helpCenter.sample.quiz.commentMeta', ai: false},
  {key: 'ai', text: 'helpCenter.quizCatalogDetail.sampleFinding', meta: 'helpCenter.quizCatalogDetail.sampleFindingMeta', ai: true},
]
</script>

<template>
  <HelpSection :title="t('helpCenter.quiz.reportsTitle')">
    <p>{{ t('helpCenter.quiz.reportsText') }}</p>
    <p>{{ t('helpCenter.quiz.reportsAcknowledge') }}</p>
    <p>{{ t('helpCenter.quizCatalogDetail.reportsRegenerateText') }}</p>
    <InfoContainer class="space-y-2">
      <div class="flex items-center gap-2">
        <font-awesome-icon :icon="['fas', 'flag']" />
        <span class="text-sm font-medium">{{ t('quiz.report.openCount', {count: notes.length}) }}</span>
      </div>
      <div v-for="note in notes" :key="note.key" class="flex flex-wrap items-start justify-between gap-3">
        <div class="min-w-0">
          <p class="text-sm">{{ t(note.text) }}</p>
          <MutedText class="block text-xs">
            <InfoBadge v-if="note.ai" class="mr-1">{{ t('quiz.check.badge') }}</InfoBadge>
            {{ t(note.meta) }}
          </MutedText>
        </div>
        <ButtonRow class="shrink-0">
          <SecondaryButton class="shrink-0 text-xs" :icon="['fas', 'rotate']" disabled>{{ t('quiz.regenerate.action') }}</SecondaryButton>
          <SecondaryButton class="shrink-0 text-xs" :icon="['fas', 'check']" disabled>{{ t('quiz.report.acknowledge') }}</SecondaryButton>
        </ButtonRow>
      </div>
    </InfoContainer>
    <p>{{ t('helpCenter.quizCatalogDetail.reportsAllText') }}</p>
    <Alert variant="info">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <span>{{ t('quiz.regenerate.reported', {count: 2}) }}</span>
        <SecondaryButton compact :icon="['fas', 'rotate']" disabled>{{ t('quiz.regenerate.allReported') }}</SecondaryButton>
      </div>
    </Alert>
  </HelpSection>
</template>
