/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, useTemplateRef} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ErrorContainer from '@/components/container/ErrorContainer.vue'
import {StationModule, StationPermission} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import NotificationsPanel from './overviewview/NotificationsPanel.vue'
import OpenMovementsPanel from './overviewview/OpenMovementsPanel.vue'
import SelfChecksPanel from './overviewview/SelfChecksPanel.vue'
import AwaitingAnswerPanel from './overviewview/AwaitingAnswerPanel.vue'
import RegistrationsPanel from './overviewview/RegistrationsPanel.vue'
import UpcomingEventsPanel from './overviewview/UpcomingEventsPanel.vue'
import TrialPanel from './overviewview/TrialPanel.vue'
import FinancePanel from './overviewview/FinancePanel.vue'
import SetupChecklist from './overviewview/SetupChecklist.vue'
import FinanceSetupChecklist from '@/components/finance/FinanceSetupChecklist.vue'
import OnboardingTaskCard from '@/components/onboarding/OnboardingTaskCard.vue'

const {t} = useI18n()
const router = useRouter()
const {isModuleEnabled, sessionInfo, hasPermission} = useSession()

/** The events still owing an answer, read again once one is declined further down the page. */
const awaitingAnswer = useTemplateRef<InstanceType<typeof AwaitingAnswerPanel>>('awaitingAnswer')

const profileIncomplete = computed(() => sessionInfo.value?.profileComplete === false)
</script>

<template>
  <ViewContent :title="t('pages.dashboard-overview.title')" :subtitle="t('pages.dashboard-overview.subtitle')">
    <div class="space-y-6">
      <SetupChecklist/>
      <FinanceSetupChecklist until-done/>
      <OnboardingTaskCard v-if="hasPermission(StationPermission.STATION_ADMINISTRATOR)" level="STATION"/>
      <OnboardingTaskCard level="MEMBER"/>
      <ErrorContainer v-if="profileIncomplete" class="flex items-center justify-between gap-4">
        <div>
          <p class="font-semibold text-sm">{{ t('dashboard.profileIncomplete') }}</p>
          <p class="text-xs">{{ t('dashboard.profileIncompleteHint') }}</p>
        </div>
        <PrimaryButton class="shrink-0" @click="router.push({ name: 'profile' })">
          {{ t('dashboard.completeProfile') }}
        </PrimaryButton>
      </ErrorContainer>

      <div class="grid grid-cols-1 lg:grid-cols-2 2xl:grid-cols-3 gap-6">
        <TrialPanel v-if="isModuleEnabled(StationModule.WAITING_LIST)"/>
        <NotificationsPanel/>
        <FinancePanel v-if="isModuleEnabled(StationModule.FINANCE)"/>
        <OpenMovementsPanel v-if="isModuleEnabled(StationModule.INVENTORY_MOVEMENTS)"/>
        <SelfChecksPanel v-if="isModuleEnabled(StationModule.INVENTORY_SELF_CHECKS)"/>
        <AwaitingAnswerPanel v-if="isModuleEnabled(StationModule.EVENTS)" ref="awaitingAnswer"/>
        <RegistrationsPanel v-if="isModuleEnabled(StationModule.EVENTS)"/>
        <UpcomingEventsPanel v-if="isModuleEnabled(StationModule.EVENTS)" @answered="awaitingAnswer?.reload()"/>
      </div>
    </div>
  </ViewContent>
</template>
