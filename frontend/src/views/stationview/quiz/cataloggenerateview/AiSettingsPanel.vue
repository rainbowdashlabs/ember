/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import AiSettingsForm from '@/components/quiz/aisettings/AiSettingsForm.vue'
import {AiVendor} from '@/api/generated/schema'

/** The AI settings under a heading, folded away until opened, for the pages that generate with AI. */
const {t} = useI18n()

const showAiSettings = ref(false)
const form = ref<InstanceType<typeof AiSettingsForm> | null>(null)

function getProvider(): AiVendor { return form.value?.getProvider() ?? AiVendor.OPENAI }
function getModel(): string { return form.value?.getModel() ?? '' }

defineExpose({getProvider, getModel})
</script>

<template>
  <div class="space-y-3">
    <div class="flex items-center justify-between flex-wrap gap-2">
      <SubHeader>{{ t('quiz.ai.settingsTitle') }}</SubHeader>
      <SecondaryButton :icon="['fas', 'brain']" @click="showAiSettings = !showAiSettings">
        {{ showAiSettings ? t('common.close') : t('quiz.ai.settingsTitle') }}
      </SecondaryButton>
    </div>
    <AiSettingsForm v-show="showAiSettings" ref="form" />
  </div>
</template>
