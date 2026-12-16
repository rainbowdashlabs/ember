/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import ColorBadge from '@/components/badge/ColorBadge.vue'
import {groupColor} from './groupColor'

/** A federation group as a coloured pill with the group icon, in the colour the group has everywhere. */
const props = defineProps<{
  uid: string
  name: string
}>()

const color = computed(() => groupColor(props.uid))
</script>

<template>
  <ColorBadge :color="color" class="gap-1 text-[10px]" data-testid="federation-group-badge">
    <font-awesome-icon :icon="['fas', 'people-group']" class="w-3 h-3 shrink-0"/>
    <span class="whitespace-nowrap">{{ name }}</span>
  </ColorBadge>
</template>
