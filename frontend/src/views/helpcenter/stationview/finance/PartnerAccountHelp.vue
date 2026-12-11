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
import Alert from '@/components/feedback/Alert.vue'
import AccountActions from '@/views/stationview/finance/accountview/AccountActions.vue'

/**
 * An account a partner station shares: the same page as an own account, without transfers and with every change
 * recorded there, including its dues, its statements and its year close.
 */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.financePartnerAccount.title')" :subtitle="t('helpCenter.financePartnerAccount.subtitle')">
    <HelpSection :title="t('helpCenter.financePartnerAccount.whatIs')">
      <p>{{ t('helpCenter.financePartnerAccount.whatIsText') }}</p>
      <div inert>
        <Alert variant="info">{{ t('finance.federation.sharedHint') }}</Alert>
      </div>
      <p>{{ t('helpCenter.financePartnerAccount.sameText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financePartnerAccount.differentTitle')">
      <p>{{ t('helpCenter.financePartnerAccount.transferText') }}</p>
      <div inert>
        <AccountActions editable :transfers="false"/>
      </div>
      <p>{{ t('helpCenter.financePartnerAccount.recordText') }}</p>
      <p>{{ t('helpCenter.financePartnerAccount.readOnlyText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.financePartnerAccount.booksTitle')">
      <p>{{ t('helpCenter.financePartnerAccount.duesText') }}</p>
      <p>{{ t('helpCenter.financePartnerAccount.statementText') }}</p>
      <p>{{ t('helpCenter.financePartnerAccount.yearText') }}</p>
      <p>{{ t('helpCenter.financePartnerAccount.archiveLimitText') }}</p>
      <p>{{ t('helpCenter.financePartnerAccount.documentsText') }}</p>
      <p>{{ t('helpCenter.financePartnerAccount.receiptText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.financePartnerAccount.tip') }}</HelpTip>
  </HelpArticle>
</template>
