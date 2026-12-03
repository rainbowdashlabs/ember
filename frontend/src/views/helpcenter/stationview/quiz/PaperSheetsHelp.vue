/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {PaperSheetSummary} from '@/api/generated/schema'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import PaperAttemptBadge from '@/components/quiz/PaperAttemptBadge.vue'
import {useDataTable} from '@/composables/useDataTable'
import PaperSheetTable from '@/views/stationview/quiz/testdetailview/papersheetlist/PaperSheetTable.vue'
import {paperSheetColumns} from '@/views/stationview/quiz/testdetailview/papersheetlist/paperSheetColumns'
import {sampleMembers} from './fixtures'
import {SAMPLE_SHEETS} from './papersheetshelp/sampleSheets'

const {t} = useI18n()

function nameOf(memberId: number): string {
  return sampleMembers.find(member => member.id === memberId)?.name ?? ''
}

const table = useDataTable<PaperSheetSummary>({
  id: 'help-quiz-paper-sheets',
  rows: SAMPLE_SHEETS,
  columns: computed(() => paperSheetColumns(t, nameOf)),
  rowKey: sheet => sheet.code,
})
</script>

<template>
  <HelpArticle :title="t('helpCenter.quizPaperSheets.title')" :subtitle="t('helpCenter.quizPaperSheets.subtitle')">
    <HelpSection :title="t('helpCenter.quizPaperSheets.whatIs')">
      <p>{{ t('helpCenter.quizPaperSheets.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizPaperSheets.printTitle')">
      <p>{{ t('helpCenter.quizPaperSheets.printText') }}</p>
      <p class="mt-2">{{ t('helpCenter.quizPaperSheets.codeText') }}</p>
      <p class="mt-2">{{ t('helpCenter.quizPaperSheets.practicalText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizPaperSheets.listTitle')">
      <p>{{ t('helpCenter.quizPaperSheets.listText') }}</p>
      <p class="mt-2">{{ t('helpCenter.quizPaperSheets.voidText') }}</p>
      <PaperSheetTable class="mt-3" :table="table" :test-id="0" can-configure/>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizPaperSheets.enterTitle')">
      <p>{{ t('helpCenter.quizPaperSheets.enterText') }}</p>
      <router-link :to="{name: 'help-quiz-paper-entry', params: {code: '0'}}" class="mt-2 inline-block">
        {{ t('helpCenter.quizPaperSheets.enterLink') }}
      </router-link>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quizPaperSheets.badgeTitle')">
      <p>{{ t('helpCenter.quizPaperSheets.badgeText') }}</p>
      <PaperAttemptBadge class="mt-2"/>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.quizPaperSheets.tip') }}</HelpTip>
  </HelpArticle>
</template>
