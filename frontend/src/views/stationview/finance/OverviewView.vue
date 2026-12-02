/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import {useSession} from '@/composables/useSession'
import OwnBankCard from './overviewview/OwnBankCard.vue'

/**
 * The reader's own side of the station's finances, one card per matter. For now that is the bank
 * details the reader is paid back to; their dues and their reimbursements join as cards of their own.
 */
const {t} = useI18n()
const {sessionInfo} = useSession()
const name = computed(() => {
  const account = sessionInfo.value?.account
  return account ? `${account.firstName} ${account.lastName}`.trim() : ''
})
</script>

<template>
  <ViewContent :title="t('pages.finance-overview.title')" :subtitle="t('pages.finance-overview.subtitle')">
    <div class="space-y-4">
      <OwnBankCard :name="name"/>
    </div>
  </ViewContent>
</template>
