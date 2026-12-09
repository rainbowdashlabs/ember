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
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import DataTable from '@/components/table/DataTable.vue'
import TRow from '@/components/table/TRow.vue'
import Td from '@/components/table/Td.vue'
import Th from '@/components/table/Th.vue'
import ReportFilterPanel from './reporthelp/ReportFilterPanel.vue'
import ReportSessionTable from '@/views/stationview/attendance/reportview/ReportSessionTable.vue'
import type {SessionMemberEntry} from '@/api/generated/schema'

const {t} = useI18n()

/** One evening of a sheet in the report: a supervisor credited with preparation beside a member who was not. */
const sampleEntries: SessionMemberEntry[] = [
  {
    memberId: 1,
    name: t('helpCenter.sample.people.maxMustermann'),
    status: 'PRESENT',
    checkIn: '2026-04-07T18:00:00',
    checkOut: '2026-04-07T19:30:00',
    hours: 2.25,
    preparationMinutes: 30,
    followUpMinutes: 15,
    billableHours: null,
  },
  {
    memberId: 2,
    name: t('helpCenter.sample.people.erikaMuster'),
    status: 'PRESENT',
    checkIn: '2026-04-07T18:00:00',
    checkOut: '2026-04-07T19:30:00',
    hours: 1.5,
    preparationMinutes: 0,
    followUpMinutes: 0,
    billableHours: null,
  },
]
</script>

<template>
  <HelpArticle :title="t('helpCenter.attendanceReport.title')" :subtitle="t('helpCenter.attendanceReport.subtitle')">
    <HelpSection :title="t('helpCenter.attendanceReport.whatIs')">
      <p>{{ t('helpCenter.attendanceReport.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.attendanceReport.filtersTitle')">
      <p>{{ t('helpCenter.attendanceReport.filtersText') }}</p>
      <p>{{ t('helpCenter.attendanceReport.filterPeriod') }}</p>
      <p>{{ t('helpCenter.attendanceReport.filterRounding') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.attendanceReport.filterExampleTitle')">
      <ReportFilterPanel />
    </HelpSection>

    <HelpSection :title="t('helpCenter.attendanceReport.presetsTitle')">
      <p>{{ t('helpCenter.attendanceReport.presetsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.attendanceReport.countedTitle')">
      <p>{{ t('helpCenter.attendanceReport.countedText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.attendanceReport.billingTitle')">
      <p>{{ t('helpCenter.attendanceReport.billingText') }}</p>
      <p>{{ t('helpCenter.attendanceReport.billingExample') }}</p>
      <p>{{ t('helpCenter.attendanceReport.billingParticipants') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.attendanceReport.extraTimeTitle')">
      <p>{{ t('helpCenter.attendanceReport.extraTimeText') }}</p>
      <NeutralContainer>
        <ReportSessionTable :entries="sampleEntries"/>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.attendanceReport.previewTitle')">
      <p>{{ t('helpCenter.attendanceReport.previewText') }}</p>
      <p>{{ t('helpCenter.attendanceReport.previewSave') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.attendanceReport.tableTitle')">
      <NeutralContainer class="space-y-3">
        <SubHeader>{{ t('attendanceReport.summary') }} – {{ t('helpCenter.sample.groups.member') }}</SubHeader>
        <DataTable plain>
          <template #head>
            <th class="text-left py-2 px-3">{{ t('attendanceReport.name') }}</th>
            <Th align="center">{{ t('attendanceReport.sessions') }}</Th>
            <Th align="center">{{ t('attendanceReport.present') }}</Th>
            <th class="text-right py-2 px-3">{{ t('attendanceReport.hours') }}</th>
          </template>
          <TRow>
            <Td>{{ t('helpCenter.sample.people.maxMustermann') }}</Td>
            <Td align="center">8</Td>
            <Td align="center">7</Td>
            <Td align="right" class="font-mono">14.0</Td>
          </TRow>
          <TRow>
            <Td>{{ t('helpCenter.sample.people.erikaMuster') }}</Td>
            <Td align="center">8</Td>
            <Td align="center">6</Td>
            <Td align="right" class="font-mono">12.5</Td>
          </TRow>
        </DataTable>
      </NeutralContainer>

      <div class="flex justify-end mt-3">
        <PrimaryButton :icon="['fas', 'download']" disabled>
          {{ t('attendanceReport.exportPdf') }}
        </PrimaryButton>
      </div>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.attendanceReport.tip') }}</HelpTip>
  </HelpArticle>
</template>
