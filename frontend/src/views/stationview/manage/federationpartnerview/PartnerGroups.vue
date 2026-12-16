/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import type {FederationGroupRef} from '@/api/generated/schema'

/**
 * The federation groups that hold a pair, each a link to its group. While one holds it, the pair ends only when the
 * station leaves that group.
 */
defineProps<{
  groups: FederationGroupRef[]
}>()

const {t} = useI18n()
</script>

<template>
  <div v-if="groups.length > 0" class="flex flex-wrap items-center gap-2" data-testid="partner-groups">
    <MutedText size="sm">
      <font-awesome-icon :icon="['fas', 'people-group']" class="mr-1"/>{{ t('federationGroups.heldBy') }}
    </MutedText>
    <NuxtLink
        v-for="group in groups"
        :key="group.uid"
        :to="{name: 'station-federation-group', params: {uid: group.uid}}"
        class="rounded-full border border-(--border) px-2 py-0.5 text-xs hover:border-primary"
    >
      {{ group.name }}
    </NuxtLink>
  </div>
</template>
