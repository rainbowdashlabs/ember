/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import IconButton from '@/components/button/IconButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import type {FederationGroupRequestView} from '@/api/generated/schema'
import {formatDate} from '@/util/format'

/** The requests waiting at a group, each let in or turned away with one press. */
defineProps<{
  requests: FederationGroupRequestView[]
}>()

const emit = defineEmits<{
  accept: [request: FederationGroupRequestView]
  decline: [request: FederationGroupRequestView]
}>()

const {t} = useI18n()
</script>

<template>
  <MutedText v-if="requests.length === 0" tag="p" size="sm">{{ t('federationGroups.noRequests') }}</MutedText>
  <ul v-else class="divide-y divide-(--border)" data-testid="group-requests">
    <li v-for="request in requests" :key="request.id" class="flex items-center gap-2 py-2">
      <span class="flex-1 min-w-0">
        <span class="block font-medium truncate">{{ request.stationName }}</span>
        <MutedText size="sm" class="block truncate">
          <font-awesome-icon :icon="['fas', request.instance ? 'globe' : 'house']" class="mr-1"/>
          {{ request.instance ?? t('federationGroups.thisInstance') }} · {{ formatDate(request.createdAt) }}
        </MutedText>
        <MutedText v-if="request.message" tag="p" size="sm" class="italic whitespace-pre-line">{{ request.message }}</MutedText>
      </span>
      <IconButton
          :icon="['fas', 'check']"
          :label="t('federationGroups.accept', {station: request.stationName})"
          class="text-success hover:bg-success/15"
          :data-testid="`request-accept-${request.id}`"
          @click="emit('accept', request)"
      />
      <IconButton
          :icon="['fas', 'xmark']"
          :label="t('federationGroups.decline', {station: request.stationName})"
          class="text-error hover:bg-error/15"
          :data-testid="`request-decline-${request.id}`"
          @click="emit('decline', request)"
      />
    </li>
  </ul>
</template>
