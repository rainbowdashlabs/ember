/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {FederationGroupInvite} from '@/api/generated/schema'
import {formatDate} from '@/util/format'

/**
 * The invites of a group that still admit a station. A new invite code is shown once, right after it is issued,
 * since only a fingerprint of it is kept.
 */
defineProps<{
  invites: FederationGroupInvite[]
  /** The code issued last, shown until the page is left. */
  issued: string | null
}>()

const emit = defineEmits<{
  issue: []
  withdraw: [invite: FederationGroupInvite]
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-3">
    <SecondaryButton :icon="['fas', 'user-plus']" data-testid="invite-issue" @click="emit('issue')">
      {{ t('federationGroups.issueInvite') }}
    </SecondaryButton>
    <div v-if="issued" class="space-y-1">
      <MutedText tag="p" size="sm">{{ t('federationGroups.issuedHint') }}</MutedText>
      <code class="block rounded-theme bg-[var(--bg-accent)] p-2 text-xs break-all select-all" data-testid="invite-code">
        {{ issued }}
      </code>
    </div>
    <MutedText v-if="invites.length === 0" tag="p" size="sm">{{ t('federationGroups.noInvites') }}</MutedText>
    <ul v-else class="divide-y divide-(--border)">
      <li v-for="invite in invites" :key="invite.id" class="flex items-center gap-2 py-2 text-sm">
        <font-awesome-icon :icon="['fas', 'key']" class="text-(--text-muted)"/>
        <span class="flex-1">
          {{ t('federationGroups.inviteValid', {from: formatDate(invite.createdAt), until: formatDate(invite.expiresAt)}) }}
        </span>
        <IconButton
            :icon="['fas', 'trash']"
            :label="t('federationGroups.withdrawInvite')"
            class="text-error hover:bg-error/15"
            @click="emit('withdraw', invite)"
        />
      </li>
    </ul>
  </div>
</template>
