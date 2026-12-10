/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {FederationGroupWaiting} from '@/api/generated/schema'
import {formatDate} from '@/util/format'

/**
 * The station's requests to join that wait for an answer. A group hosted elsewhere is known by its host until it
 * admits the station, so only its instance is shown.
 */
defineProps<{
  waiting: FederationGroupWaiting[]
}>()

const {t} = useI18n()
</script>

<template>
  <section v-if="waiting.length > 0" class="space-y-2" data-testid="group-waiting">
    <SubHeader>{{ t('federationGroups.waiting') }}</SubHeader>
    <ul class="space-y-1">
      <li v-for="join in waiting" :key="join.groupUid" class="flex items-center gap-2 text-sm">
        <font-awesome-icon :icon="['fas', 'hourglass-half']" class="text-(--text-muted)"/>
        <span class="flex-1 min-w-0 truncate">
          {{ join.groupName ?? t('federationGroups.groupOn', {host: join.hostInstance ?? ''}) }}
        </span>
        <MutedText size="sm">{{ t('federationGroups.since', {date: formatDate(join.since)}) }}</MutedText>
      </li>
    </ul>
  </section>
</template>
