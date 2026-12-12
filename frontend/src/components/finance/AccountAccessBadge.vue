/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import PrimaryBadge from '@/components/badge/PrimaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import {AccountAccess} from '@/api/generated/schema'

/** Whether the reader keeps the books of an account or only reads it. */
defineProps<{
  access: AccountAccess
}>()

const {t} = useI18n()
</script>

<template>
  <PrimaryBadge v-if="access === AccountAccess.BOOKKEEPER">{{ t('finance.access.BOOKKEEPER') }}</PrimaryBadge>
  <InfoBadge v-else-if="access === AccountAccess.VIEWER">{{ t('finance.access.VIEWER') }}</InfoBadge>
</template>
