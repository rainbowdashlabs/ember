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
import HoldsStep from '@/views/stationview/inventory/createwizardview/HoldsStep.vue'
import {applyExample, initialInventoryAnswers, InventoryExamples} from '@/views/stationview/inventory/createwizardview/inventoryWizard'
import {StationPermission} from '@/api/generated/schema'

/**
 * The inventory wizard step by step, with the questions about what an inventory holds drawn the way the
 * wizard draws them. Stations and associations both read this article.
 */
const {t} = useI18n()

const example = ref(applyExample(initialInventoryAnswers(), InventoryExamples.CLOTHING))
</script>

<template>
  <HelpArticle :title="t('helpCenter.inventoryCreateWizard.title')" :subtitle="t('helpCenter.inventoryCreateWizard.subtitle')">
    <HelpPermissionGuard :permissions="[StationPermission.INVENTORY_CREATE]" :label="t('helpCenter.permissionLabel.inventoryCreate')">
      {{ t('helpCenter.inventoryCreateWizard.permissionText') }}
    </HelpPermissionGuard>

    <HelpSection :title="t('helpCenter.inventoryCreateWizard.whatIs')">
      <p>{{ t('helpCenter.inventoryCreateWizard.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryCreateWizard.startTitle')">
      <p>{{ t('helpCenter.inventoryCreateWizard.startText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryCreateWizard.holdsTitle')">
      <p>{{ t('helpCenter.inventoryCreateWizard.holdsText') }}</p>
      <NeutralContainer class="mt-3">
        <HoldsStep v-model="example"/>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryCreateWizard.ownerTitle')">
      <p>{{ t('helpCenter.inventoryCreateWizard.ownerText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryCreateWizard.partsTitle')">
      <p>{{ t('helpCenter.inventoryCreateWizard.partsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryCreateWizard.createTitle')">
      <p>{{ t('helpCenter.inventoryCreateWizard.createText') }}</p>
      <p>{{ t('helpCenter.inventoryCreateWizard.draftText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.inventoryCreateWizard.tip') }}</HelpTip>
  </HelpArticle>
</template>
