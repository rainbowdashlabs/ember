/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {FederationGroupBan} from '@/api/generated/schema'
import {formatDate} from '@/util/format'

/** The stations removed from a group, each let back with one press. */
defineProps<{
  bans: FederationGroupBan[]
}>()

const emit = defineEmits<{
  lift: [ban: FederationGroupBan]
}>()

const {t} = useI18n()
</script>

<template>
  <MutedText v-if="bans.length === 0" tag="p" size="sm">{{ t('federationGroups.noBans') }}</MutedText>
  <ul v-else class="divide-y divide-(--border)" data-testid="group-bans">
    <li v-for="ban in bans" :key="ban.stationUid" class="flex items-center gap-2 py-2 text-sm">
      <font-awesome-icon :icon="['fas', 'ban']" class="text-error"/>
      <span class="flex-1 min-w-0 truncate">{{ ban.stationName }}</span>
      <MutedText size="sm">{{ formatDate(ban.removedAt) }}</MutedText>
      <IconButton
          :icon="['fas', 'rotate-left']"
          :label="t('federationGroups.liftBan', {station: ban.stationName})"
          :data-testid="`ban-lift-${ban.stationUid}`"
          @click="emit('lift', ban)"
      />
    </li>
  </ul>
</template>
