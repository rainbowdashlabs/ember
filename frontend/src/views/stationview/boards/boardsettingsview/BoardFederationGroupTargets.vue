/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import GroupTargetList from '@/components/input/GroupTargetList.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import BoardGrantSelects from './BoardGrantSelects.vue'
import { useStationGroups } from '@/composables/useStationGroups'
import {
    CapabilityType,
    StationUserType,
    type FederationGroupTargetResponse,
} from '@/api/generated/schema'

/**
 * The federation groups a board is shared with, each with its own mode and user type. A person whose station is
 * reached through several groups gets what all of them grant together; a partner the board is shared with directly gets only
 * what that entry grants. Nothing is drawn where the station is in no group.
 */
const targets = defineModel<FederationGroupTargetResponse[]>({ required: true })

const { t } = useI18n()
const { groups } = useStationGroups()

const picked = computed({
    get: () => targets.value.map(target => target.groupUid),
    set: (uids: string[]) => {
        const kept = targets.value.filter(target => uids.includes(target.groupUid))
        const added = uids
            .filter(uid => !kept.some(target => target.groupUid === uid))
            .map(groupUid => ({ groupUid, shareMode: 'READ_ONLY' as const, requiredUserType: StationUserType.MEMBER }))
        targets.value = [...kept, ...added]
    },
})

function targetOf(uid: string): FederationGroupTargetResponse | undefined {
    return targets.value.find(target => target.groupUid === uid)
}
</script>

<template>
    <div v-if="groups.length > 0" class="space-y-1 mb-3" data-testid="board-group-targets">
        <GroupTargetList v-model="picked" :groups="groups" :capability="CapabilityType.BOARD_SHARE">
            <template #row="{ group }">
                <div v-if="targetOf(group.uid)" class="flex items-center gap-2 flex-wrap">
                    <BoardGrantSelects :grant="targetOf(group.uid)!" />
                </div>
            </template>
        </GroupTargetList>
        <FieldHint>{{ t('boards.federationGroupsHint') }}</FieldHint>
    </div>
</template>
