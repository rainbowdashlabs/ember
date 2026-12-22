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
import BulletList from '@/components/typography/BulletList.vue'
import {StationPermission} from '@/api/generated/schema'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import TestList from '@/views/stationview/quiz/testlistview/TestList.vue'
import {sampleSubmitted, sampleTests} from '@/views/helpcenter/stationview/quiz/fixtures'
import ReaderPersonTabs from '@/components/documents/ReaderPersonTabs.vue'
import type {ReaderPerson} from '@/composables/useReaderPeople'

const samplePeople: ReaderPerson[] = [
  {id: 1, name: 'Anna Weber', own: true},
  {id: 2, name: 'Mia Weber', own: false},
]
const sampleWard = 2

const {t} = useI18n()

const tabs = [
  {key: 'tests', label: t('quiz.tests.tabTests')},
  {key: 'results', label: t('quiz.tests.tabResults')},
]

/** The member's view of the list has no attempt dates to show. */
function noDate(): null {
  return null
}
</script>

<template>
  <HelpArticle :title="t('helpCenter.quiz.testListTitle')" :subtitle="t('helpCenter.quiz.testListSubtitle')">
    <HelpSection :title="t('helpCenter.quiz.whatIsTest')">
      <p>{{ t('helpCenter.quiz.whatIsTestText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.testListHow')">
      <p>{{ t('helpCenter.quiz.testListHowText') }}</p>
      <p class="mt-2">{{ t('helpCenter.quiz.testListPaperText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.testListExampleTitle')">
      <div class="space-y-3">
        <HelpPermissionGuard :permissions="[StationPermission.TEST_CONFIGURE]" :label="t('helpCenter.permissionLabel.testConfigure')">
          <div class="flex items-center justify-end">
            <PrimaryButton :icon="['fas', 'plus']" disabled>{{ t('quiz.tests.create') }}</PrimaryButton>
          </div>
        </HelpPermissionGuard>
        <TabBar :model-value="'tests'" :tabs="tabs"/>
        <TestList
          :tests="sampleTests"
          :is-mobile="false"
          :can-configure="false"
          :can-read-results="false"
          :submitted-for="sampleSubmitted"
          :on-paper-for="sampleSubmitted"
          :attempt-count-for="() => 0"
          :attempt-started-at-for="noDate"
          :attempt-submitted-at-for="noDate"
        />
      </div>
    </HelpSection>

    <HelpPermissionGuard :permissions="[StationPermission.TEST_CONFIGURE]" :label="t('helpCenter.permissionLabel.testConfigure')">
      <HelpSection :title="t('helpCenter.quiz.createTestTitle')">
        <p>{{ t('helpCenter.quiz.createTestText') }}</p>
        <BulletList class="mt-2">
          <li>{{ t('helpCenter.quiz.createTestName') }}</li>
          <li>{{ t('helpCenter.quiz.createTestDesc') }}</li>
          <li>{{ t('helpCenter.quiz.createTestTime') }}</li>
          <li>{{ t('helpCenter.quiz.createTestShuffle') }}</li>
        </BulletList>
      </HelpSection>
    </HelpPermissionGuard>

    <HelpPermissionGuard :permissions="[StationPermission.MEMBER_GUARDIAN]" :label="t('helpCenter.roles.memberManager')">
      <HelpSection :title="t('helpCenter.quiz.testListWardsTitle')">
        <ReaderPersonTabs :model-value="sampleWard" :people="samplePeople"/>
        <p class="mt-2">{{ t('helpCenter.quiz.testListWardsText') }}</p>
      </HelpSection>
    </HelpPermissionGuard>

    <HelpTip>{{ t('helpCenter.quiz.testListTip') }}</HelpTip>
  </HelpArticle>
</template>
