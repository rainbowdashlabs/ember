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
import { useSession } from '@/composables/useSession'

/** The heading of an import of values, leading back to the import choice or, for a caretaker, to the member list. */
const { t } = useI18n()
const router = useRouter()
const { canEditMemberAccounts } = useSession()
</script>

<template>
  <div class="flex items-center justify-between">
    <SubHeader>{{ t('valueImport.title') }}</SubHeader>
    <SecondaryButton
        :icon="['fas', 'chevron-left']"
        @click="router.push({ name: canEditMemberAccounts() ? 'members-import' : 'members-list' })"
    >
      {{ t('common.back') }}
    </SecondaryButton>
  </div>
</template>
