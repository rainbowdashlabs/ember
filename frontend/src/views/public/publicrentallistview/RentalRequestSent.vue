/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SuccessContainer from '@/components/container/SuccessContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'

/** What a guest sees once a request went out: that it waits for them to confirm it through the mailed link. */
defineProps<{
  mail: string
}>()

const {t} = useI18n()
</script>

<template>
  <SuccessContainer class="space-y-3 text-center" data-testid="rental-request-sent">
    <font-awesome-icon :icon="['fas', 'circle-check']" class="text-4xl text-success"/>
    <SectionHeader>{{ t('publicRentalRequest.sentTitle') }}</SectionHeader>
    <p>{{ t('publicRentalRequest.sentText', {mail}) }}</p>
  </SuccessContainer>
</template>
