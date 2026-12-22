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
import HelpPermissionGuard from '@/components/helpcenter/HelpPermissionGuard.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import WikiDocumentPicker from '@/components/agent/WikiDocumentPicker.vue'
import {StationPermission} from '@/api/generated/schema'

/** The organisation's one place for the AI: a person's own key, the organisation's key and the wiki writer's rules. */
const {t} = useI18n()

const sampleConvention = [{ref: 'wiki:2', title: t('helpCenter.wikiAgent.sampleConvention'), stationName: null}]
</script>

<template>
  <HelpArticle :title="t('helpCenter.stationAi.title')" :subtitle="t('helpCenter.stationAi.subtitle')">
    <HelpSection :title="t('helpCenter.stationAi.whatIs')">
      <p>{{ t('helpCenter.stationAi.whatIsText') }}</p>
      <p>{{ t('helpCenter.stationAi.whereText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.stationAi.ownKeyTitle')">
      <p>{{ t('helpCenter.stationAi.ownKeyText') }}</p>
    </HelpSection>

    <HelpPermissionGuard :permissions="[StationPermission.STATION_AI]" :label="t('helpCenter.stationAi.permissionLabel')">
      <HelpSection :title="t('helpCenter.stationAi.stationKeyTitle')">
        <p>{{ t('helpCenter.stationAi.stationKeyText') }}</p>
        <NeutralContainer>
          <FieldLabel inline>
            <ToggleInput :model-value="true" disabled/>
            {{ t('quiz.ai.saveOnServer') }}
          </FieldLabel>
        </NeutralContainer>
      </HelpSection>

      <HelpSection :title="t('agent.wiki.defaultConvention')">
        <p>{{ t('helpCenter.stationAi.conventionText') }}</p>
        <NeutralContainer class="space-y-1">
          <FieldLabel>{{ t('agent.wiki.defaultConvention') }}</FieldLabel>
          <FieldHint>{{ t('agent.wiki.defaultConventionHint') }}</FieldHint>
          <WikiDocumentPicker :model-value="sampleConvention" single disabled/>
        </NeutralContainer>
      </HelpSection>
    </HelpPermissionGuard>

    <HelpTip>{{ t('helpCenter.stationAi.tip') }}</HelpTip>
  </HelpArticle>
</template>
