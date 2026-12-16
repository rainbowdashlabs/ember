/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import {CategoryDirection} from '@/api/generated/schema'

/** Whether a category takes money in, pays it out, or both. */
defineProps<{
  direction: CategoryDirection
}>()

const {t} = useI18n()
</script>

<template>
  <SuccessBadge v-if="direction === CategoryDirection.INCOME">{{ t('finance.direction.INCOME') }}</SuccessBadge>
  <ErrorBadge v-else-if="direction === CategoryDirection.EXPENSE">{{ t('finance.direction.EXPENSE') }}</ErrorBadge>
  <SecondaryBadge v-else>{{ t('finance.direction.BOTH') }}</SecondaryBadge>
</template>
