/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import PartyFinanceView from '~/views/stationview/finance/PartyFinanceView.vue'

definePageMeta({
  layout: 'station',
  name: 'finance-counterparty',
})
</script>

<template>
  <PartyFinanceView kind="counterparty" />
</template>
