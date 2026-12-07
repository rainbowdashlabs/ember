/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import SubHeader from '@/components/typography/SubHeader.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import RestrictionsField from '@/components/input/RestrictionsField.vue'
import { toRestrictionSelection } from '@/components/input/restriction'
import type { MemberGroup, Permission, UserTag } from '@/api/generated/schema'

defineProps<{
    title: string
    description: string
    roles: Permission[]
    groups: MemberGroup[]
    tags: UserTag[]
}>()

const selectedUserTypes = defineModel<string[]>('selectedUserTypes', { required: true })
const selectedGroupIds = defineModel<number[]>('selectedGroupIds', { required: true })
const selectedTagIds = defineModel<number[]>('selectedTagIds', { required: true })

/**
 * A board lets in everybody who matches any of the picked user types, groups or tags, so its restrictions always
 * read "or" and offer no switch for it.
 */
const restriction = toRestrictionSelection(selectedUserTypes, selectedGroupIds, selectedTagIds, undefined, {value: 'OR'})
</script>

<template>
    <NeutralContainer>
        <SubHeader class="text-sm mb-3">{{ title }}</SubHeader>
        <p class="text-xs text-[var(--text-muted)] mb-3">{{ description }}</p>
        <RestrictionsField
            v-model="restriction"
            :groups="groups"
            :tags="tags"
            :show-mode="false"
        />
    </NeutralContainer>
</template>
