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
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import type {Counterparty} from '@/api/generated/schema'
import {useDataTable} from '@/composables/useDataTable'
import {counterpartyColumns} from '@/views/stationview/finance/addressbookview/counterparties'
import CounterpartyTable from '@/views/stationview/finance/addressbookview/CounterpartyTable.vue'
import {SAMPLE_COUNTERPARTIES} from './sampleFinance'

/**
 * The address book: who it is for, what an entry holds, the members' bank details kept for those
 * without a login, and how a payment code helps typing a transfer into a banking app. The sample sits in an inert block.
 */
const {t} = useI18n()

const tabs = computed(() => [
  {key: 'entries', label: t('finance.addressBook.tabEntries')},
  {key: 'members', label: t('finance.addressBook.tabMembers')},
])

const table = useDataTable<Counterparty>({
  id: 'help-finance-counterparties',
  rows: SAMPLE_COUNTERPARTIES,
  columns: computed(() => counterpartyColumns(t)),
  rowKey: entry => entry.id,
})
</script>

<template>
  <HelpArticle :title="t('helpCenter.financeAddressBook.title')" :subtitle="t('helpCenter.financeAddressBook.subtitle')">
    <HelpSection :title="t('helpCenter.financeAddressBook.whatIs')">
      <p>{{ t('helpCenter.financeAddressBook.whatIsText') }}</p>
      <p>{{ t('helpCenter.financeAddressBook.whoText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeAddressBook.howTo')">
      <p>{{ t('helpCenter.financeAddressBook.createText') }}</p>
      <p>{{ t('helpCenter.financeAddressBook.actionsText') }}</p>
      <div inert class="space-y-2">
        <TabBar :model-value="'entries'" :tabs="tabs"/>
        <PrimaryButton :icon="['fas', 'plus']">{{ t('finance.addressBook.create') }}</PrimaryButton>
        <NeutralContainer>
          <CounterpartyTable :table="table" plain/>
        </NeutralContainer>
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeAddressBook.membersTitle')">
      <p>{{ t('helpCenter.financeAddressBook.membersText') }}</p>
      <p>{{ t('helpCenter.financeAddressBook.membersCodeText') }}</p>
      <p>{{ t('helpCenter.financeAddressBook.membersFormerText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financeAddressBook.codeTitle')">
      <p>{{ t('helpCenter.financeAddressBook.codeText') }}</p>
      <p>{{ t('helpCenter.financeAddressBook.codeSafeText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financeAddressBook.tip') }}</HelpTip>
  </HelpArticle>
</template>
