/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import MutedText from '@/components/typography/MutedText.vue'
import Alert from '@/components/feedback/Alert.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FederatedBoardStationGroup from './federatedboardsview/FederatedBoardStationGroup.vue'
import {useSession} from '@/composables/useSession'
import type {DiscoveredBoard, EnrichedBookmark} from '@/api/generated/schema'
import {
    discoverBoards,
    listBookmarks,
    createBookmark,
    deleteBookmark,
} from '@/api/federatedBoards'
import {useFederatedBoardBookmarks} from '@/composables/useFederatedBoardBookmarks'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {describeFailure} from '@/util/failure'
import GroupFilterChips from '@/components/input/GroupFilterChips.vue'
import {useGroupFilter} from '@/composables/useGroupFilter'

const {t} = useI18n()
const {loaded} = useSession()
const {refresh: refreshSidebarBookmarks} = useFederatedBoardBookmarks()

const boards = ref<DiscoveredBoard[]>([])
const bookmarks = ref<EnrichedBookmark[]>([])
const togglingBookmark = ref<string | null>(null)
const groupFilter = useGroupFilter(() => boards.value)

const groupedBoards = computed(() => {
    const groups = new Map<string, DiscoveredBoard[]>()
    for (const board of boards.value.filter(entry => groupFilter.passes(entry.viaGroups))) {
        const key = board.partnerStationName
        if (!groups.has(key)) {
            groups.set(key, [])
        }
        groups.get(key)!.push(board)
    }
    return groups
})

function bookmarkKey(partnerStationUid: string, remoteBoardUid: string): string {
    return `${partnerStationUid}:${remoteBoardUid}`
}

function findBookmark(partnerStationUid: string, remoteBoardUid: string): EnrichedBookmark | undefined {
    return bookmarks.value.find(b => b.partnerStationUid === partnerStationUid && b.remoteBoardUid === remoteBoardUid)
}

function isBookmarked(partnerStationUid: string, remoteBoardUid: string): boolean {
    return !!findBookmark(partnerStationUid, remoteBoardUid)
}

const {loading, failure, reload: loadData} = useAsyncLoader(async () => {
    const [discoveredBoards, existingBookmarks] = await Promise.all([
        discoverBoards(),
        listBookmarks(),
    ])
    boards.value = discoveredBoards
    bookmarks.value = existingBookmarks
}, {autoLoad: false})

async function toggleBookmark(board: DiscoveredBoard) {
    const key = bookmarkKey(board.partnerStationUid, board.remoteBoardUid)
    if (togglingBookmark.value === key) return
    togglingBookmark.value = key
    try {
        const existing = findBookmark(board.partnerStationUid, board.remoteBoardUid)
        if (existing) {
            await deleteBookmark(existing.id)
            bookmarks.value = bookmarks.value.filter(b => b.id !== existing.id)
        } else {
            const created = await createBookmark({
                partnerUid: board.partnerStationUid,
                remoteBoardUid: board.remoteBoardUid,
                remoteBoardName: board.name,
                remoteBoardShortKey: board.shortKey,
                shareMode: board.shareMode,
            })
            bookmarks.value.push({...created, partnerStationUid: board.partnerStationUid})
        }
        await refreshSidebarBookmarks()
    } catch (e) {
        failure.value = describeFailure(e, t)
    } finally {
        togglingBookmark.value = null
    }
}

watch(loaded, (v) => {
    if (v) loadData()
}, {immediate: true})
</script>

<template>
    <ViewContent
        :title="t('pages.federated-boards.title')"
        :subtitle="t('pages.federated-boards.subtitle')"
    >
        <MutedText size="sm" class="mb-4">{{ t('boards.federatedBoardsDesc') }}</MutedText>

        <Alert variant="info" class="mb-4">{{ t('boards.bookmarkHint') }}</Alert>

        <AsyncSection
            :empty="boards.length === 0"
            :empty-message="t('boards.noFederatedBoards')"
            :failure="failure"
            :loading="loading"
        >
            <GroupFilterChips v-model="groupFilter.chosen.value" :groups="groupFilter.offered.value" class="mb-4"/>
            <div class="space-y-6">
                <FederatedBoardStationGroup
                    v-for="[stationName, stationBoards] in groupedBoards"
                    :key="stationName"
                    :station-name="stationName"
                    :station-boards="stationBoards"
                    :is-bookmarked="isBookmarked"
                    @toggle-bookmark="toggleBookmark"
                />
            </div>
        </AsyncSection>
    </ViewContent>
</template>
