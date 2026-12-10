/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import { useI18n } from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MultiSelectDropdown from '@/components/input/select/MultiSelectDropdown.vue'
import BoardFederationTargetList from './BoardFederationTargetList.vue'
import BoardFederationGroupTargets from './BoardFederationGroupTargets.vue'
import FederationGroupBadge from '@/components/federationgroup/FederationGroupBadge.vue'
import { stationGroupsHere } from '@/composables/useStationGroups'
import type { FederationGroupTargetResponse, FederationTargetResponse, PartnerResponse } from '@/api/generated/schema'

export interface RoleOption {
    value: string
    label: string
}

const props = defineProps<{
    canFederate: boolean
    targets: FederationTargetResponse[]
    availablePartners: PartnerResponse[]
    hasFullMode: boolean
    addPartnerId: number | null
    federatedEditUserTypes: string[]
    roleOptions: RoleOption[]
    partnerName: (id: number) => string
}>()

/** The federation groups the board is shared with; left unbound, as in the help centre, no groups are offered. */
const groupTargets = defineModel<FederationGroupTargetResponse[]>('groupTargets')

const emit = defineEmits<{
    (e: 'update:addPartnerId', value: number | null): void
    (e: 'update:federatedEditUserTypes', value: string[]): void
    (e: 'add'): void
    (e: 'remove', index: number): void
}>()

const { t } = useI18n()

/** The station's groups, read only to show the names of the groups for a reader without the right to share. */
const stationGroups = stationGroupsHere(() => !props.canFederate && (groupTargets.value?.length ?? 0) > 0)

function groupName(uid: string): string {
    return stationGroups.value.find(group => group.uid === uid)?.name ?? ''
}
</script>

<template>
    <NeutralContainer>
        <SubHeader class="text-sm mb-3">{{ t('boards.federation') }}</SubHeader>
        <template v-if="canFederate">
            <p class="text-xs text-[var(--text-muted)] mb-3">{{ t('boards.federationShareDesc') }}</p>
            <BoardFederationGroupTargets
                v-if="groupTargets"
                :model-value="groupTargets"
                @update:model-value="groupTargets = $event"
            />
            <BoardFederationTargetList :targets="targets" :partner-name="partnerName" @remove="index => emit('remove', index)" />
            <div v-if="availablePartners.length > 0" class="flex gap-2 mt-3">
                <SelectInput :model-value="String(addPartnerId ?? '')" class="flex-1" @update:model-value="v => emit('update:addPartnerId', v ? Number(v) : null)">
                    <option value="">{{ t('boards.federationShare') }}...</option>
                    <option v-for="p in availablePartners" :key="p.partner.id" :value="String(p.partner.id)">{{ p.partnerStationName }}</option>
                </SelectInput>
                <SecondaryButton :disabled="addPartnerId == null" @click="emit('add')">
                    <font-awesome-icon :icon="['fas', 'plus']" />
                </SecondaryButton>
            </div>
            <div v-if="hasFullMode" class="mt-4">
                <FieldLabel class="mb-1">{{ t('boards.federatedEditRoles') }}</FieldLabel>
                <p class="text-xs text-[var(--text-muted)] mb-2">{{ t('boards.federatedEditRolesDesc') }}</p>
                <MultiSelectDropdown
                    :options="roleOptions"
                    :model-value="federatedEditUserTypes"
                    @update:model-value="emit('update:federatedEditUserTypes', $event)"
                />
            </div>
        </template>
        <template v-else>
            <p class="text-xs text-[var(--text-muted)] italic">{{ t('boards.federationNoPermission') }}</p>
            <div v-if="targets.length > 0" class="space-y-1 mt-2">
                <div v-for="target in targets" :key="target.partnerId" class="text-sm text-[var(--text-muted)]">
                    {{ partnerName(target.partnerId) }} - {{ target.shareMode }}
                </div>
            </div>
            <div v-if="groupTargets && groupTargets.length > 0" class="space-y-1 mt-2" data-testid="board-group-targets-readonly">
                <div v-for="target in groupTargets" :key="target.groupUid" class="flex items-center gap-2 text-sm text-[var(--text-muted)]">
                    <FederationGroupBadge v-if="groupName(target.groupUid)" :uid="target.groupUid" :name="groupName(target.groupUid)" />
                    <span>{{ target.shareMode === 'FULL' ? t('boards.shareModeFull') : t('boards.shareModeReadOnly') }}</span>
                </div>
            </div>
        </template>
    </NeutralContainer>
</template>
