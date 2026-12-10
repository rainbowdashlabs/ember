/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import { useI18n } from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import { StationUserType, type BoardShareMode } from '@/api/generated/schema'
import { StationUserTypeLabels } from '@/api/types'

/**
 * What a board share grants, for a partner and for a federation group alike: read only or full, and the user type
 * a person needs on the receiving station to see the board. The grant object is changed in place.
 */
interface BoardGrant {
    shareMode: BoardShareMode
    requiredUserType: StationUserType
}

defineProps<{
    grant: BoardGrant
}>()

const { t } = useI18n()

type SelectValue = string | number | null | undefined

function applyShareMode(grant: BoardGrant, value: SelectValue) {
    grant.shareMode = value === 'FULL' ? 'FULL' : 'READ_ONLY'
}

function applyRequiredUserType(grant: BoardGrant, value: SelectValue) {
    grant.requiredUserType = (value ?? StationUserType.MEMBER) as StationUserType
}
</script>

<template>
    <div class="flex items-center gap-1">
        <span class="text-xs text-[var(--text-muted)] shrink-0">{{ t('boards.accessMode') }}:</span>
        <SelectInput :model-value="grant.shareMode" data-testid="federation-target-mode" @update:model-value="v => applyShareMode(grant, v)">
            <option value="READ_ONLY">{{ t('boards.shareModeReadOnly') }}</option>
            <option value="FULL">{{ t('boards.shareModeFull') }}</option>
        </SelectInput>
    </div>
    <div class="flex items-center gap-1">
        <span class="text-xs text-[var(--text-muted)] shrink-0">{{ t('boards.viewUserType') }}:</span>
        <SelectInput
            :model-value="grant.requiredUserType"
            data-testid="federation-target-user-type"
            @update:model-value="v => applyRequiredUserType(grant, v)"
        >
            <option v-for="(label, userType) in StationUserTypeLabels" :key="userType" :value="userType">{{ label }}</option>
        </SelectInput>
    </div>
</template>
