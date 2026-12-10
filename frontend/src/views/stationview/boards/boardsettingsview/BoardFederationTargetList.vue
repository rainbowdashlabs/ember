/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import DeleteButton from '@/components/button/DeleteButton.vue'
import BoardGrantSelects from './BoardGrantSelects.vue'
import type { FederationTargetResponse } from '@/api/generated/schema'

defineProps<{
    targets: FederationTargetResponse[]
    partnerName: (id: number) => string
}>()

const emit = defineEmits<{
    (e: 'remove', index: number): void
}>()
</script>

<template>
    <div class="space-y-2">
        <div v-for="(target, index) in targets" :key="target.partnerId" class="flex items-center gap-2 flex-wrap">
            <span class="font-medium text-sm min-w-24">{{ partnerName(target.partnerId) }}</span>
            <BoardGrantSelects :grant="target" />
            <DeleteButton @click="emit('remove', index)" />
        </div>
    </div>
</template>
