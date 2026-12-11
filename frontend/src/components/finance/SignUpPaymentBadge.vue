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
import {SignUpPaymentState} from '@/api/generated/schema'

/**
 * Whether a sign-up paid the fee of its date, as the organisers see it: a coloured mark, never an amount. A fee not
 * asked yet shows no mark, since nothing is due before it is asked.
 */
defineProps<{
  state: SignUpPaymentState
}>()

const {t} = useI18n()
</script>

<template>
  <SuccessBadge v-if="state === SignUpPaymentState.PAID">{{ t('finance.dues.signUp.PAID') }}</SuccessBadge>
  <InfoBadge v-else-if="state === SignUpPaymentState.PARTLY_PAID">{{ t('finance.dues.signUp.PARTLY_PAID') }}</InfoBadge>
  <ErrorBadge v-else-if="state === SignUpPaymentState.OPEN">{{ t('finance.dues.signUp.OPEN') }}</ErrorBadge>
  <SecondaryBadge v-else-if="state === SignUpPaymentState.WAIVED">{{ t('finance.dues.signUp.WAIVED') }}</SecondaryBadge>
</template>
