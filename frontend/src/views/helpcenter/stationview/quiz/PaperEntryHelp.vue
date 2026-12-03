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
import PaperSheetHeader from '@/views/stationview/quiz/paperentryview/PaperSheetHeader.vue'
import PaperWriterPicker from '@/views/stationview/quiz/paperentryview/PaperWriterPicker.vue'
import PaperQuestionBlock from '@/views/stationview/quiz/paperentryview/PaperQuestionBlock.vue'
import PaperSheetStatus from '@/views/stationview/quiz/paperentryview/PaperSheetStatus.vue'
import {sampleSheet} from './paperentryhelp/paperEntrySample'

const {t} = useI18n()

const blank = computed(() => sampleSheet(t, null))
const entered = computed(() => sampleSheet(t, 1))
</script>

<template>
  <HelpArticle :title="t('helpCenter.quizPaperEntry.title')" :subtitle="t('helpCenter.quizPaperEntry.subtitle')">
    <HelpSection :title="t('helpCenter.quizPaperEntry.whatIs')">
      <p>{{ t('helpCenter.quizPaperEntry.whatIsText') }}</p>
      <p class="mt-2">{{ t('helpCenter.quizPaperEntry.openText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizPaperEntry.howTo')">
      <p>{{ t('helpCenter.quizPaperEntry.step1') }}</p>
      <p>{{ t('helpCenter.quizPaperEntry.step2') }}</p>
      <p>{{ t('helpCenter.quizPaperEntry.step3') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizPaperEntry.exampleTitle')">
      <div class="space-y-4">
        <PaperSheetHeader :sheet="blank"/>
        <PaperWriterPicker model-value="" :members="[]" :taken-ids="[]"/>
        <PaperQuestionBlock :question="blank.questions[0]!" :model-value="{ticked: [1]}"/>
        <PaperQuestionBlock :question="blank.questions[1]!" :model-value="{order: {'0': 2, '1': 1, '2': 3}}"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizPaperEntry.kindsTitle')">
      <p>{{ t('helpCenter.quizPaperEntry.kindsText') }}</p>
      <p class="mt-2">{{ t('helpCenter.quizPaperEntry.picturesText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizPaperEntry.enteredTitle')">
      <p>{{ t('helpCenter.quizPaperEntry.enteredText') }}</p>
      <PaperSheetStatus class="mt-3" :sheet="entered"/>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.quizPaperEntry.tip') }}</HelpTip>
  </HelpArticle>
</template>
