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
import RecordTable from '@/components/table/RecordTable.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {ColumnTypes, type TableColumn} from '@/components/table/tableColumn'
import {useDataTable} from '@/composables/useDataTable'

const {t} = useI18n()

interface SampleRow {
  id: number
  name: string
  inventory: string
  holder: string
  note: string
  since: string
  markedBy: string
  internalId: string
}

const rows = computed<SampleRow[]>(() => [
  {id: 1, name: t('helpCenter.inventoryDamaged.sampleJacket'), inventory: t('helpCenter.inventoryDamaged.sampleClothing'),
    holder: 'Lena Berger', note: t('helpCenter.inventoryDamaged.sampleJacketNote'), since: '2026-11-12', markedBy: 'Jonas Weber', internalId: 'SK-052'},
  {id: 2, name: t('helpCenter.inventoryDamaged.sampleRadio'), inventory: t('helpCenter.inventoryDamaged.sampleRadios'),
    holder: '', note: t('helpCenter.inventoryDamaged.sampleRadioNote'), since: '2026-11-20', markedBy: 'Jonas Weber', internalId: 'FU-007'},
])

const columns = computed<TableColumn<SampleRow>[]>(() => [
  {key: 'item', label: t('inventoryDamaged.colItem'), type: ColumnTypes.TEXT, value: row => row.name},
  {key: 'inventory', label: t('inventoryDamaged.colInventory'), type: ColumnTypes.TEXT, value: row => row.inventory},
  {key: 'holder', label: t('inventoryDamaged.colHolder'), type: ColumnTypes.TEXT, value: row => row.holder},
  {key: 'note', label: t('inventoryDamaged.colNote'), type: ColumnTypes.TEXT, value: row => row.note},
  {key: 'since', label: t('inventoryDamaged.colSince'), type: ColumnTypes.DATE, value: row => row.since},
  {key: 'markedBy', label: t('inventoryDamaged.colMarkedBy'), type: ColumnTypes.TEXT, value: row => row.markedBy},
])

const table = useDataTable<SampleRow>({id: 'help-inventory-damaged', rows: () => rows.value, columns, rowKey: row => row.id})
</script>

<template>
  <HelpArticle :title="t('helpCenter.inventoryDamaged.title')" :subtitle="t('helpCenter.inventoryDamaged.subtitle')">
    <HelpSection :title="t('helpCenter.inventoryDamaged.whatIs')">
      <p>{{ t('helpCenter.inventoryDamaged.whatIsText') }}</p>
      <p>{{ t('helpCenter.inventoryDamaged.leftOutText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryDamaged.howTo')">
      <p>{{ t('helpCenter.inventoryDamaged.markText') }}</p>
      <p>{{ t('helpCenter.inventoryDamaged.notifyText') }}</p>
      <p>{{ t('helpCenter.inventoryDamaged.swapText') }}</p>
      <p>{{ t('helpCenter.inventoryDamaged.repairText') }}</p>
      <p>{{ t('helpCenter.inventoryDamaged.procureText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryDamaged.exampleTitle')">
      <NeutralContainer>
        <RecordTable :table="table" test-id="help-inventory-damaged">
          <template #cell-item="{row, text}">
            <AppLink href="" class="font-medium">{{ text }}</AppLink>
            <MutedText tag="div">{{ row.internalId }}</MutedText>
          </template>
        </RecordTable>
        <MutedText tag="p" class="mt-3">{{ t('helpCenter.inventoryDamaged.emptyText', {empty: t('inventoryDamaged.empty')}) }}</MutedText>
      </NeutralContainer>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.inventoryDamaged.tip') }}</HelpTip>
  </HelpArticle>
</template>
