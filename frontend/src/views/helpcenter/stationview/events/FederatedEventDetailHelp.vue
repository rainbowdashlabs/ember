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
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import HeaderCard from '@/views/stationview/events/federatedeventdetailview/HeaderCard.vue'
import type {AppointmentField, SharedEvent} from '@/api/generated/schema'
import {provideSampleGroups, SAMPLE_GROUP_UID} from '@/views/helpcenter/stationview/federationGroupSamples'

const {t} = useI18n()
provideSampleGroups(t)

const EVENT: SharedEvent = {
  id: 1,
  name: 'Gemeinsame Übung mit der Nachbarwache',
  eventType: 'ONE_TIME',
  requiresRegistration: true,
  requiresConfirmation: false,
  dayOfWeek: 6,
  startTime: '09:00:00',
  endTime: '12:00:00',
  description: 'Treffpunkt ist der Hof der Wache. Bringt eure Einsatzkleidung mit.',
  repeatUntil: null,
  repeatCount: null,
  eventGroup: null,
  viaGroups: [SAMPLE_GROUP_UID],
}

const PUBLIC_FIELDS: AppointmentField[] = [
  {
    id: 1,
    eventId: 1,
    name: 'Treffpunkt',
    value: 'Hof der Wache',
    fieldType: 'TEXT',
    config: {perDate: false, selfRegistration: false, required: false, managersOnly: false, calendarLocation: false},
    position: 0,
    overview: false,
    isPublic: true,
    attendanceFieldId: null,
    selfRegistrationState: null,
  readerInWholeGroup: false,
  },
]
</script>

<template>
  <HelpArticle :title="t('helpCenter.federatedEventDetail.title')"
               :subtitle="t('helpCenter.federatedEventDetail.subtitle')">
    <HelpSection :title="t('helpCenter.federatedEventDetail.whatIs')">
      <p>{{ t('helpCenter.federatedEventDetail.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federatedEventDetail.howTo')">
      <p>{{ t('helpCenter.federatedEventDetail.howToStep1') }}</p>
      <p>{{ t('helpCenter.federatedEventDetail.howToStep2') }}</p>
      <p>{{ t('helpCenter.federationGroupShare.badgeText') }}</p>
      <p>{{ t('helpCenter.federatedEventDetail.howToStep3') }}</p>
      <div class="space-y-4">
        <SecondaryButton :icon="['fas', 'arrow-left']" compact>{{ t('common.back') }}</SecondaryButton>
        <HeaderCard :event="EVENT" :public-fields="PUBLIC_FIELDS"/>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federatedEventDetail.registrationTitle')">
      <p>{{ t('helpCenter.federatedEventDetail.registrationText') }}</p>
      <p>{{ t('helpCenter.federatedEventDetail.questionsText') }}</p>
      <p>{{ t('helpCenter.federatedEventDetail.fullText') }}</p>
      <p>{{ t('helpCenter.federatedEventDetail.toldText') }}</p>
      <p>{{ t('helpCenter.federatedEventDetail.confirmOwnText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federatedEventDetail.signingTitle')">
      <p>{{ t('helpCenter.federatedEventDetail.signingText') }}</p>
      <p>{{ t('helpCenter.federatedEventDetail.signingCopyText') }}</p>
      <p>{{ t('helpCenter.federatedEventDetail.signingAgreementText') }}</p>
      <p>{{ t('helpCenter.federatedEventDetail.signingWithdrawText') }}</p>
      <p>{{ t('helpCenter.federatedEventDetail.signingLaterText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federatedEventDetail.visibleTitle')">
      <p>{{ t('helpCenter.federatedEventDetail.visibleText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.federatedEventDetail.tip') }}</HelpTip>
  </HelpArticle>
</template>
