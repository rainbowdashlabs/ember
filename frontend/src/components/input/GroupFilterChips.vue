/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import type {FederationGroupSummary} from '@/api/generated/schema'
import {groupColor} from '@/components/federationgroup/groupColor'

/**
 * A filter by federation group as a row of coloured chips, one per group, of which at most one is chosen. Choosing
 * the chosen chip again shows everything. Nothing is drawn while there is no group to choose from.
 */
defineProps<{
  groups: readonly FederationGroupSummary[]
}>()

const chosen = defineModel<string | null>({required: true})

const {t} = useI18n()

function toggle(uid: string) {
  chosen.value = chosen.value === uid ? null : uid
}
</script>

<template>
  <div v-if="groups.length > 0" class="flex flex-wrap items-center gap-2" role="group" :aria-label="t('groupShare.filterLabel')" data-testid="group-filter">
    <font-awesome-icon :icon="['fas', 'filter']" class="text-(--text-muted)"/>
    <button
        v-for="group in groups"
        :key="group.uid"
        type="button"
        class="inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-semibold border-2 transition-opacity"
        :class="chosen === group.uid ? 'text-white' : 'opacity-70 hover:opacity-100'"
        :style="chosen === group.uid
          ? {backgroundColor: groupColor(group.uid), borderColor: groupColor(group.uid)}
          : {borderColor: groupColor(group.uid), color: groupColor(group.uid)}"
        :aria-pressed="chosen === group.uid"
        :data-testid="`group-filter-${group.uid}`"
        @click="toggle(group.uid)"
    >
      <font-awesome-icon :icon="['fas', 'people-group']" class="w-3 h-3"/>
      {{ group.name }}
    </button>
  </div>
</template>
