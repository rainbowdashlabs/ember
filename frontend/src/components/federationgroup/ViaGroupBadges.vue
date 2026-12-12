/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, inject} from 'vue'
import type {FederationGroupSummary} from '@/api/generated/schema'
import {STATION_GROUPS} from '@/composables/useStationGroups'
import FederationGroupBadge from './FederationGroupBadge.vue'

/**
 * The federation groups a shared item reached the station through, as badges.
 *
 * <p>The names come from the station's own groups; a uid the station does not know, as after leaving a group, is
 * left out rather than shown as a bare identifier. Without `groups` they come from the view above, which hands
 * them down with `provideStationGroups`.
 */
const props = defineProps<{
  viaGroups: readonly string[] | null | undefined
  groups?: readonly FederationGroupSummary[]
}>()

const provided = inject(STATION_GROUPS, null)
const stationGroups = computed(() => props.groups ?? provided?.value ?? [])

const known = computed(() => (props.viaGroups ?? [])
    .map(uid => stationGroups.value.find(group => group.uid === uid))
    .filter((group): group is FederationGroupSummary => group !== undefined))
</script>

<template>
  <span v-if="known.length > 0" class="inline-flex flex-wrap items-center gap-1" data-testid="via-group-badges">
    <FederationGroupBadge v-for="group in known" :key="group.uid" :uid="group.uid" :name="group.name"/>
  </span>
</template>
