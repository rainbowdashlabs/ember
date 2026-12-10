/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import PrimaryBadge from '@/components/badge/PrimaryBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import {GroupRole} from '@/api/generated/schema'

/** A station's role in a federation group: a crown for a managing station, a plain badge for a member. */
defineProps<{
  role: GroupRole
}>()

const {t} = useI18n()
</script>

<template>
  <PrimaryBadge v-if="role === GroupRole.MANAGER">
    <font-awesome-icon :icon="['fas', 'crown']" class="mr-1"/>{{ t('federationGroups.role.MANAGER') }}
  </PrimaryBadge>
  <SecondaryBadge v-else>{{ t('federationGroups.role.MEMBER') }}</SecondaryBadge>
</template>
