/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import HelpPermissionGuard from '@/components/helpcenter/HelpPermissionGuard.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import {EventType, StationPermission} from '@/api/generated/schema'
import EventScheduleFields from '@/views/stationview/events/eventshared/form/EventScheduleFields.vue'

/**
 * The appointment wizard step by step, with its "what and when" step drawn with the wizard's own fields.
 * Stations and associations both read this article.
 */
const {t} = useI18n()

const eventType = ref<string>(EventType.RECURRING)
const dayOfWeek = ref('2')
const startTime = ref('2027-03-02T19:00')
const endTime = ref('2027-03-02T21:00')
const repeatUntil = ref('')
const repeatCount = ref<number | undefined>(undefined)
</script>

<template>
  <HelpArticle :title="t('helpCenter.eventWizard.title')" :subtitle="t('helpCenter.eventWizard.subtitle')">
    <HelpPermissionGuard :permissions="[StationPermission.EVENT_EDIT]" :label="t('helpCenter.permissionLabel.eventEdit')">
      {{ t('helpCenter.eventWizard.permissionText') }}
    </HelpPermissionGuard>

    <HelpSection :title="t('helpCenter.eventWizard.whatIs')">
      <p>{{ t('helpCenter.eventWizard.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.eventWizard.templateTitle')">
      <p>{{ t('helpCenter.eventWizard.templateText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.eventWizard.stepsTitle')">
      <p>{{ t('helpCenter.eventWizard.stepsText') }}</p>
      <NeutralContainer class="mt-3 space-y-3">
        <EventScheduleFields
            v-model:day-of-week="dayOfWeek" v-model:end-time="endTime" v-model:event-type="eventType"
            v-model:repeat-count="repeatCount" v-model:repeat-until="repeatUntil" v-model:start-time="startTime"
        />
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.eventWizard.feeTitle')">
      <p>{{ t('helpCenter.eventWizard.feeText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.eventWizard.createTitle')">
      <p>{{ t('helpCenter.eventWizard.createText') }}</p>
      <p>{{ t('helpCenter.eventWizard.draftText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.eventWizard.tip') }}</HelpTip>
  </HelpArticle>
</template>
