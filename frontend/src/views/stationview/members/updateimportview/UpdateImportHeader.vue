/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import SubHeader from '@/components/typography/SubHeader.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'

/** The heading of an import of values, leading back to the member list it is opened from. */
const { t } = useI18n()
const router = useRouter()
</script>

<template>
  <div class="flex items-center justify-between">
    <SubHeader>{{ t('valueImport.title') }}</SubHeader>
    <SecondaryButton
        :icon="['fas', 'chevron-left']"
        @click="router.push({ name: 'members-list' })"
    >
      {{ t('common.back') }}
    </SecondaryButton>
  </div>
</template>
