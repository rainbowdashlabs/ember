/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import GroupLogo from '@/components/federationgroup/GroupLogo.vue'
import GroupRoleBadge from '@/components/federationgroup/GroupRoleBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import type {FederationGroupSummary} from '@/api/generated/schema'

/**
 * One group of the station as a link to its page: logo, name, the station's role, how many stations are in it and
 * where it is hosted.
 */
defineProps<{
  group: FederationGroupSummary
}>()

const {t} = useI18n()
</script>

<template>
  <NuxtLink
      :to="{name: 'station-federation-group', params: {uid: group.uid}}"
      class="flex items-center gap-3 rounded-theme border border-(--border) p-3 hover:border-primary"
      :data-testid="`group-${group.uid}`"
  >
    <GroupLogo :url="group.logoUrl" :name="group.name"/>
    <span class="flex-1 min-w-0">
      <span class="block font-medium truncate">{{ group.name }}</span>
      <span class="block text-xs text-(--text-muted) truncate">
        <font-awesome-icon :icon="['fas', group.hostInstance ? 'globe' : 'house']" class="mr-1"/>
        {{ group.hostInstance ?? t('federationGroups.hostedHere') }} · {{ group.hostStationName }}
      </span>
    </span>
    <InfoBadge v-if="group.handover" :title="t('federationGroups.handoverRunningHint')">
      <font-awesome-icon :icon="['fas', 'hourglass-half']" class="mr-1"/>{{ t('federationGroups.handoverShort') }}
    </InfoBadge>
    <SecondaryBadge :title="t('federationGroups.memberCount')">
      <font-awesome-icon :icon="['fas', 'building']" class="mr-1"/>{{ group.memberCount }}
    </SecondaryBadge>
    <GroupRoleBadge :role="group.role"/>
  </NuxtLink>
</template>
