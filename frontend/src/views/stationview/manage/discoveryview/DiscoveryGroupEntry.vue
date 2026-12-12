/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import GroupLogo from '@/components/federationgroup/GroupLogo.vue'
import type {DiscoveredGroup} from '@/api/generated/schema'

/**
 * One federation group as the discovery page lists it: its logo and name, where it is hosted and by whom, its
 * description and how many stations are in it. What the reader can do with it goes in the slot.
 */
defineProps<{
  group: Pick<DiscoveredGroup, 'name' | 'logoUrl' | 'instanceHost' | 'hostStationName' | 'description' | 'memberCount'>
}>()

const {t} = useI18n()
</script>

<template>
  <div class="flex items-center gap-3 rounded-theme border border-(--border) p-3">
    <GroupLogo :url="group.logoUrl" :name="group.name"/>
    <span class="flex-1 min-w-0">
      <span class="block font-medium truncate">{{ group.name }}</span>
      <MutedText size="sm" class="block truncate">
        <font-awesome-icon :icon="['fas', group.instanceHost ? 'globe' : 'house']" class="mr-1"/>
        {{ group.instanceHost ?? t('federationGroups.thisInstance') }} · {{ group.hostStationName }}
      </MutedText>
      <MutedText v-if="group.description" size="sm" class="block truncate">{{ group.description }}</MutedText>
    </span>
    <SecondaryBadge :title="t('federationGroups.memberCount')">
      <font-awesome-icon :icon="['fas', 'building']" class="mr-1"/>{{ group.memberCount }}
    </SecondaryBadge>
    <slot/>
  </div>
</template>
