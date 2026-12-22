/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import ResultFigures from '@/views/stationview/quiz/myresultsview/ResultFigures.vue'
import {sampleQuizResult} from './fixtures'

const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.quizResults.title')" :subtitle="t('helpCenter.quizResults.subtitle')">
    <HelpSection :title="t('helpCenter.quizResults.whatTitle')">
      <p>{{ t('helpCenter.quizResults.whatText') }}</p>
      <NeutralContainer inert class="mt-3 space-y-1">
        <span class="block font-medium">{{ sampleQuizResult.testTitle }}</span>
        <ResultFigures :summary="sampleQuizResult" />
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizResults.whenTitle')">
      <p>{{ t('helpCenter.quizResults.whenText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizResults.guardiansTitle')">
      <p>{{ t('helpCenter.quizResults.guardiansText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.quizResults.tip') }}</HelpTip>
  </HelpArticle>
</template>
