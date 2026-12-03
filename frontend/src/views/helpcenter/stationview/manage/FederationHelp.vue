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
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import {ref} from 'vue'
import THead from '@/components/table/THead.vue'
import TRow from '@/components/table/TRow.vue'
import Td from '@/components/table/Td.vue'
import Th from '@/components/table/Th.vue'
import BulletList from '@/components/typography/BulletList.vue'

const {t} = useI18n()

const dummyKbImport = ref(true)
const dummyKbExport = ref(false)
const dummyQuizImport = ref(true)
const dummyQuizExport = ref(true)
const dummyProtocolImport = ref(false)
const dummyProtocolExport = ref(false)
const dummyEventImport = ref(true)
const dummyEventExport = ref(false)
const dummyBoardImport = ref(false)
const dummyBoardExport = ref(false)
const dummyNewsImport = ref(true)
const dummyNewsExport = ref(true)
const dummyInventoryImport = ref(false)
const dummyInventoryExport = ref(false)
const dummyPausedImport = ref(true)
const dummyPausedExport = ref(false)
</script>

<template>
  <HelpArticle :title="t('helpCenter.federation.title')" :subtitle="t('helpCenter.federation.subtitle')">
    <HelpSection :title="t('helpCenter.federation.whatIs')">
      <p>{{ t('helpCenter.federation.whatIsText') }}</p>
      <p>{{ t('helpCenter.federation.whatIsText2') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federation.partnerListTitle')">
      <p>{{ t('helpCenter.federation.partnerListText') }}</p>
      <p>{{ t('helpCenter.federation.partnerListText2') }}</p>
    </HelpSection>

    <NeutralContainer>
      <div class="space-y-2">
        <div class="flex items-center gap-2">
          <div class="flex-1 min-w-0">
            <div class="font-medium text-sm">{{ t('helpCenter.sample.stations.jfMusterstadt') }}</div>
            <div class="text-xs text-(--text-muted)">v1</div>
          </div>
          <SuccessBadge>{{ t('federation.active') }}</SuccessBadge>
          <PrimaryButton compact disabled>
            <font-awesome-icon :icon="['fas', 'sliders']" class="mr-1" /> {{ t('federation.manage') }}
          </PrimaryButton>
        </div>
        <div class="flex items-center gap-2">
          <div class="flex-1 min-w-0">
            <div class="font-medium text-sm">{{ t('helpCenter.sample.stations.jfBeispieldorf') }}</div>
            <div class="text-xs text-(--text-muted)">v1</div>
          </div>
          <SecondaryBadge>{{ t('federation.pending') }}</SecondaryBadge>
          <PrimaryButton compact disabled>
            <font-awesome-icon :icon="['fas', 'sliders']" class="mr-1" /> {{ t('federation.manage') }}
          </PrimaryButton>
        </div>
        <div class="flex items-center gap-2">
          <div class="flex-1 min-w-0">
            <div class="font-medium text-sm">{{ t('helpCenter.sample.stations.jfAltenburg') }}</div>
            <div class="text-xs text-(--text-muted)">v1</div>
          </div>
          <ErrorBadge>{{ t('federation.suspended') }}</ErrorBadge>
          <PrimaryButton compact disabled>
            <font-awesome-icon :icon="['fas', 'sliders']" class="mr-1" /> {{ t('federation.manage') }}
          </PrimaryButton>
        </div>
      </div>
    </NeutralContainer>

    <HelpSection :title="t('helpCenter.federation.statusTitle')">
      <BulletList>
        <li><SuccessBadge>{{ t('federation.active') }}</SuccessBadge> - {{ t('helpCenter.federation.statusActive') }}</li>
        <li><SecondaryBadge>{{ t('federation.pending') }}</SecondaryBadge> - {{ t('helpCenter.federation.statusPending') }}</li>
        <li><ErrorBadge>{{ t('federation.suspended') }}</ErrorBadge> - {{ t('helpCenter.federation.statusSuspended') }}</li>
      </BulletList>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federation.addPartnerTitle')">
      <p>{{ t('helpCenter.federation.addPartnerText') }}</p>
      <ol class="list-decimal pl-5 space-y-1 text-sm">
        <li>{{ t('helpCenter.federation.step1') }}</li>
        <li>{{ t('helpCenter.federation.step2') }}</li>
        <li>{{ t('helpCenter.federation.step3') }}</li>
        <li>{{ t('helpCenter.federation.step4') }}</li>
      </ol>
    </HelpSection>

    <NeutralContainer>
      <div class="space-y-3">
        <div>
          <span class="text-sm font-medium">{{ t('federation.createInvite') }}</span>
          <p class="text-xs text-(--text-muted)">{{ t('federation.createInviteHint') }}</p>
        </div>
        <div class="p-3 bg-(--bg) rounded font-mono text-lg text-center select-all border border-bg-light-accent dark:border-bg-dark-accent">
          EMBER-A3F2-K7X9
        </div>
        <div class="border-t border-bg-light-accent dark:border-bg-dark-accent pt-3">
          <span class="text-sm font-medium">{{ t('federation.acceptInvite') }}</span>
          <p class="text-xs text-(--text-muted)">{{ t('federation.acceptInviteHint') }}</p>
        </div>
      </div>
    </NeutralContainer>

    <HelpSection :title="t('helpCenter.federation.acrossInstancesTitle')">
      <p>{{ t('helpCenter.federation.acrossInstancesText') }}</p>
      <p>{{ t('helpCenter.federation.acrossInstancesText2') }}</p>
      <p>{{ t('helpCenter.federation.acrossInstancesText3') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federation.requestsTitle')">
      <p>{{ t('helpCenter.federation.requestsText') }}</p>
      <p>{{ t('helpCenter.federation.requestsText2') }}</p>
      <p>{{ t('helpCenter.federation.requestsText3') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.federation.capabilitiesTitle')">
      <p>{{ t('helpCenter.federation.capabilitiesText') }}</p>
      <p>{{ t('helpCenter.federation.capabilitiesText2') }}</p>
    </HelpSection>

    <NeutralContainer>
      <table class="w-full text-sm">
        <thead>
          <THead>
            <th class="text-left py-2 px-3 font-medium">{{ t('federation.feature') }}</th>
            <Th align="center" class="font-medium w-32">{{ t('federation.receive') }}</th>
            <Th align="center" class="font-medium w-32">{{ t('federation.send') }}</th>
          </THead>
        </thead>
        <tbody>
          <TRow>
            <Td>{{ t('federation.cap.kb') }}</Td>
            <Td align="center"><ToggleInput v-model="dummyKbImport" /></Td>
            <Td align="center"><ToggleInput v-model="dummyKbExport" /></Td>
          </TRow>
          <TRow>
            <Td>{{ t('federation.cap.quiz') }}</Td>
            <Td align="center"><ToggleInput v-model="dummyQuizImport" /></Td>
            <Td align="center"><ToggleInput v-model="dummyQuizExport" /></Td>
          </TRow>
          <TRow>
            <Td>{{ t('federation.cap.protocol') }}</Td>
            <Td align="center"><ToggleInput v-model="dummyProtocolImport" /></Td>
            <Td align="center"><ToggleInput v-model="dummyProtocolExport" /></Td>
          </TRow>
          <TRow>
            <Td>{{ t('federation.cap.event') }}</Td>
            <Td align="center"><ToggleInput v-model="dummyEventImport" /></Td>
            <Td align="center"><ToggleInput v-model="dummyEventExport" /></Td>
          </TRow>
          <TRow>
            <Td>{{ t('federation.cap.board') }}</Td>
            <Td align="center"><ToggleInput v-model="dummyBoardImport" /></Td>
            <Td align="center"><ToggleInput v-model="dummyBoardExport" /></Td>
          </TRow>
          <TRow>
            <Td>{{ t('federation.cap.news') }}</Td>
            <Td align="center"><ToggleInput v-model="dummyNewsImport" /></Td>
            <Td align="center"><ToggleInput v-model="dummyNewsExport" /></Td>
          </TRow>
          <TRow>
            <Td>{{ t('federation.cap.inventory') }}</Td>
            <Td align="center"><ToggleInput v-model="dummyInventoryImport" /></Td>
            <Td align="center"><ToggleInput v-model="dummyInventoryExport" /></Td>
          </TRow>
        </tbody>
      </table>
    </NeutralContainer>

    <HelpSection :title="t('helpCenter.federation.compatibilityTitle')">
      <p>{{ t('helpCenter.federation.compatibilityText') }}</p>
      <p>{{ t('helpCenter.federation.compatibilityText2') }}</p>
    </HelpSection>

    <NeutralContainer>
      <table class="w-full text-sm">
        <tbody>
          <TRow>
            <Td>
              {{ t('federation.cap.board') }}
              <ErrorBadge class="ml-2">
                <font-awesome-icon :icon="['fas', 'triangle-exclamation']" class="mr-1"/>
                {{ t('federation.featureIncompatible') }}
              </ErrorBadge>
            </Td>
            <Td align="center" class="w-32"><ToggleInput v-model="dummyPausedImport" /></Td>
            <Td align="center" class="w-32"><ToggleInput v-model="dummyPausedExport" /></Td>
          </TRow>
        </tbody>
      </table>
    </NeutralContainer>

    <HelpSection :title="t('helpCenter.federation.suspendTitle')">
      <p>{{ t('helpCenter.federation.suspendText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.federation.tip') }}</HelpTip>
  </HelpArticle>
</template>
