/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ErrorButton from '@/components/button/ErrorButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import { useSession } from '@/composables/useSession'
import { goBack } from '@/util/goBack'

/**
 * The head of a member's page. Back returns to wherever the page was opened from, an inventory's
 * table as much as the member list, and to the member list when the page was the first in the tab.
 */
const props = defineProps<{
  memberId: number
  canEdit: boolean
  /** Whether the reader may not edit members but writes some of this member's answers through a group of theirs. */
  editsCaredFields?: boolean
  formerSuccess: boolean
  deleteSuccess: boolean
}>()

const emit = defineEmits<{
  'open-former-modal': []
  'open-delete-modal': []
}>()

const { t } = useI18n()
const router = useRouter()
const { canManageMembers } = useSession()
</script>

<template>
  <div class="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
    <ButtonRow>
      <SecondaryButton :icon="['fas', 'chevron-left']" @click="goBack(router, { name: 'members-list' })">
        {{ t('memberDetail.back') }}
      </SecondaryButton>
    </ButtonRow>
    <ButtonRow v-if="canEdit || editsCaredFields" align="end">
      <ErrorButton v-if="canEdit && canManageMembers() && !formerSuccess && !deleteSuccess" :icon="['fas', 'user-slash']" @click="emit('open-former-modal')">
        {{ t('memberDetail.markFormer') }}
      </ErrorButton>
      <ErrorButton v-if="canEdit && canManageMembers() && !deleteSuccess && !formerSuccess" :icon="['fas', 'trash']" @click="emit('open-delete-modal')">
        {{ t('memberDetail.deleteData') }}
      </ErrorButton>
      <PrimaryButton data-testid="member-edit" :icon="['fas', 'pen']" @click="router.push({ name: 'members-edit', params: { id: props.memberId } })">
        {{ t('memberDetail.edit') }}
      </PrimaryButton>
    </ButtonRow>
  </div>
</template>
