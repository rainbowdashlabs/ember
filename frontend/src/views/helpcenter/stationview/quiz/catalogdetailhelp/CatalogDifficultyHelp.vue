/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import AiDifficultyRangeSelect from '@/components/quiz/AiDifficultyRangeSelect.vue'
import DifficultySpread from '@/components/quiz/DifficultySpread.vue'
import {sampleDifficulties} from './catalogDetailSamples'

/** The difficulty range a catalog sets for the AI, and how its questions spread around it. */
const {t} = useI18n()
</script>

<template>
  <HelpSection :title="t('helpCenter.quizCatalogDetail.difficultyTitle')">
    <p>{{ t('helpCenter.quizCatalogDetail.difficultyText') }}</p>
    <p>{{ t('helpCenter.quizCatalogDetail.difficultyWrongText') }}</p>
    <p>{{ t('helpCenter.quizCatalogDetail.spreadText') }}</p>
    <NeutralContainer class="space-y-3">
      <AiDifficultyRangeSelect :model-value="{min: 3, max: 5}" disabled />
      <DifficultySpread :catalog-difficulty="{min: 3, max: 5}" :difficulties="sampleDifficulties" />
    </NeutralContainer>
  </HelpSection>
</template>
