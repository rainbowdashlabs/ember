/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import AiDifficultySelect from '@/components/quiz/AiDifficultySelect.vue'
import DifficultySpread from '@/components/quiz/DifficultySpread.vue'
import {sampleDifficulties} from './catalogDetailSamples'

/** The difficulty a catalog sets for the AI, and how its questions spread around it. */
const {t} = useI18n()
</script>

<template>
  <HelpSection :title="t('helpCenter.quizCatalogDetail.difficultyTitle')">
    <p>{{ t('helpCenter.quizCatalogDetail.difficultyText') }}</p>
    <p>{{ t('helpCenter.quizCatalogDetail.difficultyWrongText') }}</p>
    <p>{{ t('helpCenter.quizCatalogDetail.spreadText') }}</p>
    <NeutralContainer class="space-y-3">
      <AiDifficultySelect :model-value="4" disabled />
      <DifficultySpread :catalog-difficulty="4" :difficulties="sampleDifficulties" />
    </NeutralContainer>
  </HelpSection>
</template>
