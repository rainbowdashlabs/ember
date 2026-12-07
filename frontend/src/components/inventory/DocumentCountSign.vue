/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import AppIcon from '@/components/display/AppIcon.vue'
import MutedText from '@/components/typography/MutedText.vue'

/** A file sign with the number of documents something has, shown only where it has any. */
defineProps<{
  count: number
}>()

const {t} = useI18n()
</script>

<template>
  <MutedText v-if="count > 0" size="sm" :title="t('inventory.documents.count', {count})"
             :aria-label="t('inventory.documents.count', {count})">
    <AppIcon :icon="['fas', 'file-lines']"/> {{ count }}
  </MutedText>
</template>
