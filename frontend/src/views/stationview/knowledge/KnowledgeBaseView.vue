/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import Alert from '@/components/feedback/Alert.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {describeFailure} from '@/util/failure'
import SearchInput from '@/components/input/text/SearchInput.vue'
import KbBreadcrumb from './knowledgebaseview/KbBreadcrumb.vue'
import KbBrowseSection from './knowledgebaseview/KbBrowseSection.vue'
import KbCreateModals from './knowledgebaseview/KbCreateModals.vue'
import KbDeleteModals from './knowledgebaseview/KbDeleteModals.vue'
import KbEditModals from './knowledgebaseview/KbEditModals.vue'
import KbShareModals from './knowledgebaseview/KbShareModals.vue'
import KbFiltersBar from './knowledgebaseview/KbFiltersBar.vue'
import KbSearchResults from './knowledgebaseview/KbSearchResults.vue'
import KbMoveModal from './knowledgebaseview/KbMoveModal.vue'
import KbBulkModals from './knowledgebaseview/KbBulkModals.vue'
import KbTrashView from './knowledgebaseview/KbTrashView.vue'
import {useKbSelection} from './knowledgebaseview/useKbSelection'
import {useKbMoveTarget} from './knowledgebaseview/useKbMoveTarget'
import {useKbBrowse} from './knowledgebaseview/useKbBrowse'
import {useKbFilters} from './knowledgebaseview/useKbFilters'
import {useGroupFilter} from '@/composables/useGroupFilter'
import {useKbNavigation, type KbRoutes} from './knowledgebaseview/useKbNavigation'
import {useKbItems} from './knowledgebaseview/useKbItems'
import {useKbSearch} from './knowledgebaseview/useKbSearch'
import {useKbShareLink} from './knowledgebaseview/useKbShareLink'
import {useSession} from '@/composables/useSession'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {knowledgeBase} from '@/api'
import {downloadAuthed} from '@/util/downloadAuthed'
import {levelCovers, type FavouriteEntry} from '@/api/knowledgeBase'
import {KbAccessLevel, type KbFileSummary, type KbFolder} from '@/api/generated/schema'
import {useKbFavourites} from '@/composables/useKbFavourites'

const props = defineProps<{
  /** The pages this knowledge base is mounted on, which differ when an association opens its own. */
  routes?: KbRoutes
  /** The heading, when the station's own wording is not the right one. */
  title?: string
  subtitle?: string
}>()

const {t} = useI18n()
const {canEditKnowledge, loaded, isKbPublic} = useSession()

const viewMode = ref<'grid' | 'list'>('grid')

const navigation = useKbNavigation(props.routes)
const browse = useKbBrowse(navigation)
const filters = useKbFilters(browse)
const groupFilter = useGroupFilter(
    () => [...browse.sharedFiles.value, ...browse.sharedFolders.value],
    {chosen: filters.filterGroupUid, enabled: () => filters.showFederated.value},
)
const search = useKbSearch(filters)

const {
    folderParam, isFavouritesView, isTrashView, currentFolderId,
    folderPage, filePage, federatedFilePage, favouritesPage, sharedFolderPage,
    navigateToFolder, navigateToTrash, navigateToSharedFolder, sharedFolderId,
} = navigation
const {
    currentFolder, breadcrumbs, currentLevel, folderLevels, fileLevels,
    loading, failure, loadData, copySharedFile,
    publicIds, federatedIds, narrowIds, folderKey, fileKey, sharedTrail,
} = browse
const favourites = useKbFavourites()

async function loadFavourites() {
    try {
        await favourites.load()
    } catch (e) {
        failure.value = {...describeFailure(e, t), message: t('kb.favouritesLoadFailed')}
    }
}

async function toggleFavourite(entry: FavouriteEntry, event?: MouseEvent) {
    event?.stopPropagation()
    try {
        await favourites.toggle(entry)
    } catch (e) {
        failure.value = {...describeFailure(e, t), message: t('kb.favouriteUnavailable')}
    }
}
const {
    showFederated, filterStationId, filterGroupUid, filterTag, allKbTags, partnerStations,
    filteredFolders, filteredFiles, filteredSharedFiles, filteredSharedFolders, loadTags,
} = filters
const {searchQuery, searchResults, searching, isSearching, filteredSearchResults, onSearchInput} = search
const {shareCopied, copyShareLink} = useKbShareLink(currentFolder)

/**
 * Whether anything may be created in the folder currently open. The server refuses a creation in a
 * folder the reader may only read, so the menu that offers it has to follow the same rule.
 */
const canCreateHere = computed(() => canEditKnowledge() && levelCovers(currentLevel.value, KbAccessLevel.WRITE))

const createModalsRef = ref<InstanceType<typeof KbCreateModals> | null>(null)
const editModalsRef = ref<InstanceType<typeof KbEditModals> | null>(null)
const shareModalsRef = ref<InstanceType<typeof KbShareModals> | null>(null)

const {
    show: showDeleteFolderModal,
    target: deleteFolderTarget,
    request: confirmDeleteFolder,
    confirm: handleDeleteFolder,
} = useConfirmAction<KbFolder>({
    onConfirm: f => knowledgeBase.deleteFolder(f.id),
    onSuccess: () => loadData(),
    failure,
})

const {
    show: showDeleteFileModal,
    target: deleteFileTarget,
    request: confirmDeleteFile,
    confirm: handleDeleteFile,
} = useConfirmAction<KbFileSummary>({
    onConfirm: f => knowledgeBase.deleteFile(f.id),
    onSuccess: () => loadData(),
    failure,
})

async function exportFilePdf(file: KbFileSummary) {
    try {
        await downloadAuthed(knowledgeBase.pdfExportUrl(file.id), `${file.name}.pdf`)
    } catch (e) {
        failure.value = {...describeFailure(e, t), message: t('kb.pdfExportFailed')}
    }
}

async function downloadFile(file: KbFileSummary) {
    try {
        await downloadAuthed(knowledgeBase.rawFileUrl(file))
    } catch (e) {
        failure.value = {...describeFailure(e, t), message: t('kb.downloadFailed')}
    }
}

const move = useKbMoveTarget()
const bulkModalsRef = ref<InstanceType<typeof KbBulkModals> | null>(null)
const notice = ref('')

/**
 * The tree the move dialogs pick from, read once per visit rather than per dialog, and only for a
 * reader who is offered a move at all.
 */
async function loadFolderTree() {
    if (!canEditKnowledge()) return
    await move.reloadFolders()
}

async function afterMove() {
    await Promise.all([loadData(), loadFolderTree()])
}

async function afterBulk(message: string) {
    notice.value = message
    selection.clear()
    await afterMove()
}

const {items, toSearchItems} = useKbItems(
    {
        folders: filteredFolders,
        files: filteredFiles,
        sharedFiles: filteredSharedFiles,
        sharedFolders: filteredSharedFolders,
        publicIds,
        federatedIds,
        narrowIds,
        folderKey,
        fileKey,
        favourites,
        currentFolder,
        isFavouritesView,
        canManage: computed(() => canEditKnowledge()),
        folderLevels,
        fileLevels,
    },
    {
        folderPage,
        filePage,
        federatedFilePage,
        favouritesPage,
        editFolder: folder => editModalsRef.value?.openFolder(folder),
        shareFolder: folder => shareModalsRef.value?.openFolder(folder),
        moveFolder: move.moveFolder,
        deleteFolder: confirmDeleteFolder,
        editFile: file => editModalsRef.value?.openFile(file),
        shareFile: file => shareModalsRef.value?.openFile(file),
        moveFile: move.moveFile,
        deleteFile: confirmDeleteFile,
        exportFilePdf,
        downloadFile,
        copySharedFile,
        sharedFolderPage,
        toggleFavourite,
    },
)

const searchItems = computed(() => toSearchItems(filteredSearchResults.value))

const selection = useKbSelection(items, currentFolderId)

/**
 * The folder standing open, at the head of the page. "Wiki" is true of every folder in it and so
 * shows a reader nothing about where they are, and it is what the tab and a bookmark end up
 * carrying. A caller naming its own title (the association's copy of this screen) keeps it, and the
 * word stands at the top of the wiki, where no folder is open.
 */
const pageTitle = computed(() => props.title ?? currentFolder.value?.name ?? t('pages.kb-browse.title'))

watch([folderParam, sharedFolderId], () => {
    notice.value = ''
    loadData()
})

watch(loaded, (isLoaded) => {
    if (isLoaded) { loadData(); loadTags(); loadFolderTree(); loadFavourites() }
}, {immediate: true})
</script>

<template>
    <ViewContent
        :title="pageTitle"
        :subtitle="subtitle ?? t('pages.kb-browse.subtitle')"
    >
        <slot name="before"/>

        <FailureAlert :failure="failure" class="mb-4"/>
        <Alert v-if="notice" variant="info" class="mb-4" data-testid="kb-bulk-notice">{{ notice }}</Alert>

        <div v-if="!isTrashView" class="mb-4">
            <SearchInput
                v-model="searchQuery"
                :placeholder="t('kb.search')"
                @input="onSearchInput"
            />
        </div>

        <KbFiltersBar
            v-if="!isTrashView"
            v-model:show-federated="showFederated"
            v-model:filter-station-id="filterStationId"
            v-model:filter-tag="filterTag"
            v-model:filter-group-uid="filterGroupUid"
            :partner-stations="partnerStations"
            :groups="groupFilter.offered.value"
            :all-kb-tags="allKbTags"
            @refresh="onSearchInput"
        />

        <KbBreadcrumb
            v-if="!isSearching && !isTrashView"
            :current-folder="currentFolder"
            :breadcrumbs="breadcrumbs"
            :shared-trail="sharedTrail"
            :is-favourites-view="isFavouritesView"
            :is-kb-public="isKbPublic()"
            :share-copied="shareCopied"
            :view-mode="viewMode"
            :can-manage="canEditKnowledge()"
            @navigate-shared="navigateToSharedFolder"
            @navigate="navigateToFolder"
            @toggle-view-mode="viewMode = viewMode === 'grid' ? 'list' : 'grid'"
            @copy-share-link="copyShareLink"
            @open-trash="navigateToTrash"
        />

        <KbTrashView
            v-if="isTrashView"
            @back="navigateToFolder(null)"
            @restored="loadData()"
        />

        <KbSearchResults
            v-else-if="isSearching"
            :items="searchItems"
            :searching="searching"
            :total-count="searchResults.length"
        />

        <KbBrowseSection
            v-else
            :loading="loading"
            :current-folder="currentFolder"
            :view-mode="viewMode"
            :items="items"
            :can-manage="canCreateHere"
            :selecting="selection.selecting.value"
            :selected-keys="selection.selectedKeys.value"
            :selected-count="selection.selectedCount.value"
            @create-folder="createModalsRef?.openCreateFolder()"
            @create-markdown="createModalsRef?.openCreateFile()"
            @upload="createModalsRef?.openUpload()"
            @youtube="createModalsRef?.openYoutube()"
            @link="createModalsRef?.openLink()"
            @import-document="createModalsRef?.openImportDocument()"
            @toggle-selecting="selection.toggleSelecting"
            @toggle-select="selection.toggle"
            @move-selection="bulkModalsRef?.openMove()"
            @tag-selection="bulkModalsRef?.openTags()"
            @delete-selection="bulkModalsRef?.openDelete()"
            @clear-selection="selection.clear"
        />

        <KbCreateModals
            ref="createModalsRef"
            :current-folder-id="currentFolderId"
            @created="loadData()"
            @error="(reported) => failure = reported"
        />

        <KbEditModals
            ref="editModalsRef"
            @saved="loadData()"
        />

        <KbShareModals
            ref="shareModalsRef"
            @saved="loadData()"
        />

        <KbDeleteModals
            v-model:show-folder="showDeleteFolderModal"
            v-model:show-file="showDeleteFileModal"
            :folder="deleteFolderTarget"
            :file="deleteFileTarget"
            @confirm-folder="handleDeleteFolder"
            @confirm-file="handleDeleteFile"
        />

        <KbMoveModal
            v-model:show="move.showMove.value"
            :folder="move.movingFolder.value"
            :file="move.movingFile.value"
            :folders="move.folders.value"
            @moved="afterMove"
            @error="(reported) => failure = reported"
        />

        <KbBulkModals
            ref="bulkModalsRef"
            :folder-ids="selection.selectedFolderIds.value"
            :file-ids="selection.selectedFileIds.value"
            :folders="move.folders.value"
            @done="afterBulk"
            @error="(reported) => failure = reported"
        />
    </ViewContent>
</template>
