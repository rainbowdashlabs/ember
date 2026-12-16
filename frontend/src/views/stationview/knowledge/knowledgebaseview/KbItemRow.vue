/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import RowLink from '@/components/navigation/RowLink.vue'
import StationBadge from '@/components/badge/StationBadge.vue'
import ViaGroupBadges from '@/components/federationgroup/ViaGroupBadges.vue'
import PillBadge from '@/components/badge/PillBadge.vue'
import KbReachEye from './KbReachEye.vue'
import MutedIcon from '@/components/display/MutedIcon.vue'
import KbItemSelectBox from './KbItemSelectBox.vue'
import KbItemRowMedia from './KbItemRowMedia.vue'
import KbItemActions from './KbItemActions.vue'
import {formatDate} from '@/util/format'
import type {KbItem} from './useKbItems'

const props = defineProps<{
    item: KbItem
    /** Marking is on, and this entry is one of this station's own. */
    selectable?: boolean
    selected?: boolean
}>()

const emit = defineEmits<{
    toggleSelect: [key: string, value: boolean, shift: boolean]
}>()

function onCheckboxClick(event: MouseEvent) {
    emit('toggleSelect', props.item.key, !props.selected, event.shiftKey)
}
</script>

<template>
    <RowLink :to="item.to">
        <div
            data-testid="kb-item"
            class="flex items-center gap-2 px-3 py-1.5 hover:bg-[var(--bg-accent)] transition-colors group"
            :class="item.to ? 'cursor-pointer' : ''"
        >
            <KbItemSelectBox
                v-if="selectable"
                :selected="selected"
                class="flex flex-shrink-0 cursor-pointer select-none items-center"
                @pick="onCheckboxClick"
            />

            <KbItemRowMedia :item="item"/>

            <font-awesome-icon
                v-if="item.favourite"
                :icon="['fas', 'star']"
                class="text-xs text-yellow-500 flex-shrink-0"
            />

            <span class="text-sm font-medium truncate min-w-0 flex-1">{{ item.title }}</span>
            <MutedIcon v-if="item.restricted" :icon="['fas', 'lock']" class="flex-shrink-0 ml-1"/>
            <KbReachEye v-if="item.shared" :reach="item.shared" class="ml-1"/>
            <span v-if="item.levelLabel" class="hidden sm:block flex-shrink-0">
                <PillBadge class="text-[10px] text-[var(--text-muted)] border border-[var(--border)] px-2 py-0.5">
                    {{ item.levelLabel }}
                </PillBadge>
            </span>
            <StationBadge v-if="item.stationName" :station-name="item.stationName"/>
            <ViaGroupBadges :via-groups="item.viaGroups"/>

            <span v-if="item.countLabel" class="text-xs text-[var(--text-muted)]">{{ item.countLabel }}</span>
            <span
                v-else-if="item.description"
                class="hidden sm:block text-xs text-[var(--text-muted)] truncate max-w-48"
            >
                {{ item.description }}
            </span>
            <span class="hidden md:block text-xs text-[var(--text-muted)] w-16 text-right flex-shrink-0">
                {{ item.typeLabel }}
            </span>
            <span class="hidden md:block text-xs text-[var(--text-muted)] w-24 text-right flex-shrink-0">
                {{ item.updatedAt ? formatDate(item.updatedAt) : '' }}
            </span>

            <KbItemActions :actions="item.actions" hover-group/>
        </div>
    </RowLink>
</template>
