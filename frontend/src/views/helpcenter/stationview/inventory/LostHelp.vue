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
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import Th from '@/components/table/Th.vue'
import Td from '@/components/table/Td.vue'
import DataTable from '@/components/table/DataTable.vue'
import TRow from '@/components/table/TRow.vue'
import MutedText from '@/components/typography/MutedText.vue'

/** Help for the list of lost pieces under Inventar → Organisation → Verloren. */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.inventoryLost.title')" :subtitle="t('helpCenter.inventoryLost.subtitle')">
    <HelpSection :title="t('helpCenter.inventoryLost.whatIs')">
      <p>{{ t('helpCenter.inventoryLost.whatIsText') }}</p>
      <p>{{ t('helpCenter.inventoryLost.howText') }}</p>
      <p>{{ t('helpCenter.inventoryLost.notifyText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLost.exampleTitle')">
      <NeutralContainer>
        <DataTable>
          <template #head>
            <Th>{{ t('inventory.overview.colItem') }}</Th>
            <Th>{{ t('inventory.overview.colOwner') }}</Th>
            <Th>{{ t('inventory.overview.colLostSince') }}</Th>
          </template>
          <TRow>
            <Td>
              <div class="font-medium">{{ t('helpCenter.sample.equipment.helmet') }} <MutedText size="base" class="font-normal">[M]</MutedText></div>
              <MutedText tag="div">INV-0042</MutedText>
            </Td>
            <Td>{{ t('helpCenter.sample.people.erikaMusterfrau') }}</Td>
            <Td><ErrorBadge>01.05.2026</ErrorBadge></Td>
          </TRow>
        </DataTable>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryLost.actionsTitle')">
      <p>{{ t('helpCenter.inventoryLost.replacedText') }}</p>
      <p>{{ t('helpCenter.inventoryLost.foundText') }}</p>
      <p>{{ t('helpCenter.inventoryLost.procureText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.inventoryLost.tip') }}</HelpTip>
  </HelpArticle>
</template>
