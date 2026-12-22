/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import AiSettingsForm from '@/components/quiz/aisettings/AiSettingsForm.vue'
import WikiConventionSetting from '@/components/agent/WikiConventionSetting.vue'
import { StationModule, StationPermission } from '@/api/generated/schema'
import { usePermissions } from '@/composables/usePermissions'

/**
 * The one place for the AI: the provider, model and key a person uses, the key the whole organisation falls back on,
 * and the writing rules the wiki writer preselects. The organisation's part needs its AI settings permission; pages
 * that use the AI only link here.
 */
const { t } = useI18n()
const { hasPermission, isModuleEnabled } = usePermissions()

const setsWikiDefault = computed(() => hasPermission(StationPermission.STATION_AI)
  && isModuleEnabled(StationModule.KNOWLEDGE_BASE))
</script>

<template>
  <ViewContent :title="t('pages.station-ai-settings.title')" :subtitle="t('pages.station-ai-settings.subtitle')">
    <div class="space-y-6">
      <AiSettingsForm />
      <template v-if="setsWikiDefault">
        <SectionHeader>{{ t('agent.wiki.defaultConvention') }}</SectionHeader>
        <NeutralContainer>
          <WikiConventionSetting />
        </NeutralContainer>
      </template>
    </div>
  </ViewContent>
</template>
