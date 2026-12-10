/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import {PartnerSignUpState} from '@/api/generated/schema'

/**
 * Where the fee of a partner station's member stands on the collective invoice to the partner station, as the
 * organisers see it: a coloured mark, never an amount.
 */
defineProps<{
  state: PartnerSignUpState
}>()

const {t} = useI18n()
</script>

<template>
  <SuccessBadge v-if="state === PartnerSignUpState.PAID">{{ t('finance.dues.partner.PAID') }}</SuccessBadge>
  <InfoBadge v-else-if="state === PartnerSignUpState.PARTLY_PAID">{{ t('finance.dues.partner.PARTLY_PAID') }}</InfoBadge>
  <ErrorBadge v-else-if="state === PartnerSignUpState.OPEN">{{ t('finance.dues.partner.OPEN') }}</ErrorBadge>
  <SecondaryBadge v-else>{{ t(`finance.dues.partner.${state}`) }}</SecondaryBadge>
</template>
