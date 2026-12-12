/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import BulletList from '@/components/typography/BulletList.vue'
import LiveQuizTiles from '@/components/quiz/live/LiveQuizTiles.vue'
import {liveTiles} from '@/components/quiz/live/liveTiles'
import LiveQuizRanking from '@/views/stationview/quiz/livequizhostview/LiveQuizRanking.vue'
import {QuizQuestionType} from '@/api/generated/schema'

/**
 * The live quiz on the projector: starting it from a catalog, how phones join it with the code, how a question runs
 * from the countdown to the reveal, how points are counted and where the answers end up.
 */
const {t} = useI18n()

const sampleTiles = computed(() => liveTiles(
  QuizQuestionType.MULTIPLE_CHOICE,
  {options: [
    {text: t('helpCenter.quizLive.sampleRight'), correct: true},
    {text: t('helpCenter.quizLive.sampleWrong'), correct: false},
  ]},
  [],
  [t('quiz.live.true'), t('quiz.live.false')],
))

const sampleRanking = computed(() => [
  {memberId: 1, name: 'Lena M.', total: 2350, gained: 1250, place: 1},
  {memberId: 2, name: 'Tom W.', total: 1800, gained: 900, place: 2},
  {memberId: 3, name: 'Paul A.', total: 900, gained: 0, place: 3},
])
</script>

<template>
  <HelpArticle :title="t('helpCenter.quizLive.title')" :subtitle="t('helpCenter.quizLive.subtitle')">
    <HelpSection :title="t('helpCenter.quizLive.whatTitle')">
      <p>{{ t('helpCenter.quizLive.whatText') }}</p>
    </HelpSection>
    <HelpSection :title="t('helpCenter.quizLive.startTitle')">
      <BulletList>
        <li>{{ t('helpCenter.quizLive.startStep') }}</li>
        <li>{{ t('helpCenter.quizLive.scopeStep') }}</li>
        <li>{{ t('helpCenter.quizLive.timeStep') }}</li>
      </BulletList>
    </HelpSection>
    <HelpSection :title="t('helpCenter.quizLive.joinTitle')">
      <p>{{ t('helpCenter.quizLive.joinText') }}</p>
      <HelpTip>{{ t('helpCenter.quizLive.tip') }}</HelpTip>
    </HelpSection>
    <HelpSection :title="t('helpCenter.quizLive.runTitle')">
      <BulletList>
        <li>{{ t('helpCenter.quizLive.runStart') }}</li>
        <li>{{ t('helpCenter.quizLive.runQuestion') }}</li>
        <li>{{ t('helpCenter.quizLive.runReveal') }}</li>
        <li>{{ t('helpCenter.quizLive.runEnd') }}</li>
      </BulletList>
      <LiveQuizTiles :tiles="sampleTiles" :counts="[7, 2]" revealed class="mt-2"/>
    </HelpSection>
    <HelpSection :title="t('helpCenter.quizLive.phoneTitle')">
      <p>{{ t('helpCenter.quizLive.phoneText') }}</p>
    </HelpSection>
    <HelpSection :title="t('helpCenter.quizLive.pointsTitle')">
      <p>{{ t('helpCenter.quizLive.pointsText') }}</p>
      <LiveQuizRanking :standings="sampleRanking" class="mt-2"/>
      <p class="mt-2">{{ t('helpCenter.quizLive.trainingText') }}</p>
    </HelpSection>
    <HelpSection :title="t('helpCenter.quizLive.endTitle')">
      <p>{{ t('helpCenter.quizLive.endText') }}</p>
    </HelpSection>
  </HelpArticle>
</template>
