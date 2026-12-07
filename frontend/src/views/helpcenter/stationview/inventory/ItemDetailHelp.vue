/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import SuccessButton from '@/components/button/SuccessButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import Th from '@/components/table/Th.vue'
import Td from '@/components/table/Td.vue'
import DataTable from '@/components/table/DataTable.vue'
import TRow from '@/components/table/TRow.vue'
import MetadataSection from './itemdetailhelp/MetadataSection.vue'
import DefectPanel from '@/views/stationview/inventory/itemdetailview/DefectPanel.vue'
import {ItemCustody, ItemOwner, type InventoryItem} from '@/api/generated/schema'
import AttachmentsPanel from '@/components/attachments/AttachmentsPanel.vue'
import {samplePieceDocuments, sampleReader} from './documentsSample'

const {t} = useI18n()

const pieceDocuments = computed(() => sampleReader(samplePieceDocuments(t), t))

/** A damaged jacket as the piece page shows it, with its note and who reported the damage. */
const damagedSample = computed<InventoryItem>(() => ({
  id: 1, inventoryId: 1, internalId: 'SK-052', name: t('helpCenter.itemDetail.defectSampleName'), sizeId: null, artId: null,
  metadata: {fields: {}}, assignedTo: null, lostAt: null, lostNote: null, lostNoteBy: null, ownerKind: ItemOwner.STATION,
  ownerClusterId: null, ownerStationId: null, loanRequestItemId: null, custody: ItemCustody.AT_STATION, custodyStationId: null,
  custodyPartnerStationId: null, custodyMovementId: null, containerId: null, defectAt: '2026-11-12T08:00:00Z',
  defectNote: t('helpCenter.itemDetail.defectSampleNote'), defectBy: 9,
}) as InventoryItem)
</script>

<template>
  <HelpArticle :title="t('helpCenter.itemDetail.title')" :subtitle="t('helpCenter.itemDetail.subtitle')">
    <HelpSection :title="t('helpCenter.itemDetail.whatIs')">
      <p>{{ t('helpCenter.itemDetail.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.itemDetail.howTo')">
      <p>{{ t('helpCenter.itemDetail.howToText') }}</p>
    </HelpSection>

    <MetadataSection/>

    <HelpSection :title="t('helpCenter.itemDetail.actionsTitle')">
      <p>{{ t('helpCenter.itemDetail.actionsText') }}</p>
      <p>{{ t('helpCenter.itemDetail.actionsMovementText') }}</p>

      <NeutralContainer class="space-y-3">
        <SubHeader>{{ t('itemDetail.actions') }}</SubHeader>
        <ButtonRow>
          <PrimaryButton :icon="['fas', 'user-plus']">
            {{ t('itemDetail.assign') }}
          </PrimaryButton>
          <SecondaryButton :icon="['fas', 'user-minus']">
            {{ t('itemDetail.unassign') }}
          </SecondaryButton>
          <ErrorButton :icon="['fas', 'triangle-exclamation']">
            {{ t('itemDetail.markLost') }}
          </ErrorButton>
          <SuccessButton :icon="['fas', 'check']">
            {{ t('itemDetail.markFound') }}
          </SuccessButton>
        </ButtonRow>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.itemDetail.defectTitle')">
      <p>{{ t('helpCenter.itemDetail.defectText') }}</p>
      <p>{{ t('helpCenter.itemDetail.defectRepairText') }}</p>
      <DefectPanel :item="damagedSample" :members="[{id: 9, name: 'Jonas Weber'}]" may-give-up :on-movement="false" preview/>
    </HelpSection>

    <HelpSection :title="t('helpCenter.itemDetail.documentsTitle')">
      <p>{{ t('helpCenter.itemDetail.documentsText') }}</p>
      <p>{{ t('helpCenter.itemDetail.documentsEditText') }}</p>
      <AttachmentsPanel :reader="pieceDocuments" :title="t('inventory.documents.title')"/>
    </HelpSection>

    <HelpSection :title="t('helpCenter.itemDetail.assignModalTitle')">
      <p>{{ t('helpCenter.itemDetail.assignModalText') }}</p>

      <NeutralContainer class="space-y-3">
        <SectionHeader>{{ t('itemDetail.assignTitle') }}</SectionHeader>
        <SelectInput :model-value="''">
          <option value="">{{ t('itemDetail.selectMember') }}</option>
          <option>{{ t('helpCenter.sample.people.maxMustermann') }}</option>
          <option>{{ t('helpCenter.sample.people.erikaMusterfrau') }}</option>
        </SelectInput>
        <ButtonRow pair align="end">
          <SecondaryButton>{{ t('common.cancel') }}</SecondaryButton>
          <PrimaryButton disabled>{{ t('itemDetail.assign') }}</PrimaryButton>
        </ButtonRow>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.itemDetail.ownerTitle')">
      <p>{{ t('helpCenter.itemDetail.ownerText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.itemDetail.historyTitle')">
      <p>{{ t('helpCenter.itemDetail.historyText') }}</p>

      <NeutralContainer class="space-y-3">
        <SubHeader>{{ t('itemDetail.history') }}</SubHeader>
        <DataTable>
          <template #head>
            <Th>{{ t('itemDetail.member') }}</Th>
            <Th>{{ t('itemDetail.givenOut') }}</Th>
            <Th>{{ t('itemDetail.returned') }}</Th>
          </template>
          <TRow>
            <Td class="font-medium">{{ t('helpCenter.sample.people.maxMustermann') }}</Td>
            <Td muted>15.03.2026</Td>
            <Td muted>{{ t('itemDetail.current') }}</Td>
          </TRow>
          <TRow>
            <Td class="font-medium">{{ t('helpCenter.sample.people.janSchmidt') }}</Td>
            <Td muted>10.01.2026</Td>
            <Td muted>14.03.2026</Td>
          </TRow>
          <TRow>
            <Td class="font-medium">{{ t('helpCenter.sample.people.erikaMusterfrau') }}</Td>
            <Td muted>01.09.2025</Td>
            <Td muted>09.01.2026</Td>
          </TRow>
        </DataTable>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.itemDetail.lossReportTitle')">
      <p>{{ t('helpCenter.itemDetail.lossReportText') }}</p>
      <p>{{ t('helpCenter.itemDetail.lossReportNoteText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.itemDetail.notesTitle')">
      <p>{{ t('helpCenter.itemDetail.notesText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.itemDetail.tip') }}</HelpTip>
  </HelpArticle>
</template>
