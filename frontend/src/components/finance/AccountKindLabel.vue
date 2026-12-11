/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import AppIcon from '@/components/display/AppIcon.vue'
import type {AccountKind} from '@/api/generated/schema'
import {ACCOUNT_KIND_ICONS} from './accounts'

/** The kind of an account, bank, cash box or clearing account, with its icon. */
defineProps<{
  kind: AccountKind
}>()

const {t} = useI18n()
</script>

<template>
  <span class="inline-flex items-center gap-2 whitespace-nowrap">
    <AppIcon :icon="ACCOUNT_KIND_ICONS[kind]" class="text-(--text-muted)"/>
    {{ t(`finance.kind.${kind}`) }}
  </span>
</template>
