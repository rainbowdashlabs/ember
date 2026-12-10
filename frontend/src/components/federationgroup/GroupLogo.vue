/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import AuthImage from '@/components/display/AuthImage.vue'

/**
 * A federation group's logo, or a group icon where it has none.
 *
 * <p>A logo served to members needs the reader's session and is fetched with it; the copy of a remote group's logo
 * this instance keeps for discovery is public and loads as it is. The address the server gives starts with the API's
 * own prefix, which the fetching client adds itself.
 */
const props = withDefaults(defineProps<{
  url: string | null
  name: string
  large?: boolean
}>(), {
  large: false,
})

const API_PREFIX = '/api/v1'

const publicUrl = computed(() => props.url?.startsWith(`${API_PREFIX}/public/`) ? props.url : null)
const sessionUrl = computed(() => {
  if (!props.url || publicUrl.value) return null
  return props.url.startsWith(API_PREFIX) ? props.url.slice(API_PREFIX.length) : props.url
})
const size = computed(() => props.large ? 'w-14 h-14' : 'w-10 h-10')
</script>

<template>
  <img v-if="publicUrl" :src="publicUrl" :alt="name" :class="size" class="rounded-full object-cover shrink-0"/>
  <AuthImage v-else-if="sessionUrl" :src="sessionUrl" :alt="name" :class="size" class="rounded-full object-cover shrink-0">
    <template #error>
      <span :class="size" class="rounded-full bg-[var(--bg-accent)] flex items-center justify-center shrink-0">
        <font-awesome-icon :icon="['fas', 'people-group']" class="text-[var(--text-muted)]"/>
      </span>
    </template>
  </AuthImage>
  <span v-else :class="size" class="rounded-full bg-[var(--bg-accent)] flex items-center justify-center shrink-0">
    <font-awesome-icon :icon="['fas', 'people-group']" class="text-[var(--text-muted)]"/>
  </span>
</template>
