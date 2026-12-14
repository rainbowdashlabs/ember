/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import Modal from '@/components/feedback/Modal.vue'
import PagesListContent from './pageslistview/PagesListContent.vue'
import PageVisibilityModal from './pageslistview/PageVisibilityModal.vue'
import PageShareLinkBody from './pageslistview/PageShareLinkBody.vue'
import RenamePublicSectionModal from './pageslistview/RenamePublicSectionModal.vue'
import {siteEntries, topLevelOrderAfterMove} from './pageslistview/siteEntries'
import {
    listPages,
    createPage,
    deletePage,
    duplicatePage,
    setVisibility,
    getPageShareLink,
    replacePageShareLink,
    setLandingPage,
} from '@/api/pageManage'
import {listPublicSections, renamePublicSection, saveSiteOrder, setPublicSectionShown} from '@/api/publicSections'
import {
    StationPermission,
    type PageShareLinkResponse,
    type PageVisibility,
    type PublicSectionResponse,
    type StationPage,
} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmDelete} from '@/composables/useConfirmDelete'
import {describeFailure, FailureKind, type Failure} from '@/util/failure'

const {t} = useI18n()
const router = useRouter()
const {hasPermission} = useSession()

const canEdit = computed(() => hasPermission(StationPermission.PAGE_EDIT))
const canManage = computed(() => hasPermission(StationPermission.PAGE_MANAGER))

const pages = ref<StationPage[]>([])

const showCreateModal = ref(false)
const newTitle = ref('')
const newParentId = ref<string>('')

const landingPageId = ref<number | null>(null)

const sections = ref<PublicSectionResponse[]>([])

const entries = computed(() => siteEntries(pages.value, sections.value))

const topLevelPages = computed(() =>
    pages.value.filter(p => p.parentId == null),
)

const {loading, failure: loadFailure, reload} = useAsyncLoader(async () => {
    const [result, builtIn] = await Promise.all([listPages(), listPublicSections()])
    pages.value = result.pages
    landingPageId.value = result.landingPageId
    sections.value = builtIn
})

/** What the reader's last action ran into, kept apart from the list never having arrived. */
const actionFailure = ref<Failure | null>(null)

/**
 * Doing something to a page and then fetching the list again, which are two things and not one.
 *
 * <p>They shared an attempt, so a page that really was created or duplicated, followed by a list that
 * failed to come back, read as a creation that had failed, and pressing the button again made a
 * second copy of it.
 */
async function act(change: () => Promise<unknown>) {
    actionFailure.value = null
    try {
        await change()
    } catch (e) {
        actionFailure.value = describeFailure(e, t)
        return false
    }
    await reload()
    if (loadFailure.value) {
        actionFailure.value = {...loadFailure.value, message: t('failure.staleAfterAction')}
        loadFailure.value = null
    }
    return true
}

function openCreateModal() {
    newTitle.value = ''
    newParentId.value = ''
    showCreateModal.value = true
}

async function confirmCreate() {
    if (!newTitle.value.trim()) return
    const parentIdNum = newParentId.value ? Number(newParentId.value) : null
    const title = newTitle.value.trim()
    if (await act(() => createPage(title, parentIdNum))) showCreateModal.value = false
}

const {
    show: showDeleteModal,
    target: deleteTarget,
    requestDelete,
    confirm: confirmDelete,
} = useConfirmDelete<StationPage>({
    onDelete: p => deletePage(p.id),
    onSuccess: () => reload(),
    failure: actionFailure,
})

async function onDuplicate(page: StationPage) {
    await act(() => duplicatePage(page.id))
}

const visibilityPage = ref<StationPage | null>(null)
const visibilityFailure = ref<Failure | null>(null)

const sharePage = ref<StationPage | null>(null)
const shareOpen = ref(false)
const shareLink = ref<PageShareLinkResponse | null>(null)
const shareFailure = ref<Failure | null>(null)
const shareBusy = ref(false)

async function onChooseVisibility(visibility: PageVisibility) {
    const page = visibilityPage.value
    if (!page) return
    visibilityFailure.value = null
    try {
        await setVisibility(page.id, visibility)
    } catch (e) {
        visibilityFailure.value = describeFailure(e, t)
        return
    }
    visibilityPage.value = null
    await reload()
    if (loadFailure.value) {
        actionFailure.value = {...loadFailure.value, message: t('failure.staleAfterAction')}
        loadFailure.value = null
    }
}

async function onShareLink(page: StationPage) {
    sharePage.value = page
    shareFailure.value = null
    shareLink.value = null
    shareOpen.value = true
    try {
        shareLink.value = await getPageShareLink(page.id)
    } catch (e) {
        shareFailure.value = describeFailure(e, t)
    }
}

/**
 * Puts a new link in place of the one the page has.
 *
 * <p>A refusal used to be reported as somebody else having replaced it first, whatever had actually
 * happened. Only the server signalling that the link had moved on means that; a missing right or a dropped
 * connection means something else entirely, and reloading to see the newer link gets nowhere.
 */
async function onReplaceShareLink() {
    const page = sharePage.value
    if (!page) return
    shareBusy.value = true
    shareFailure.value = null
    try {
        shareLink.value = await replacePageShareLink(page.id, shareLink.value?.token ?? null)
    } catch (e) {
        const described = describeFailure(e, t)
        shareFailure.value = described.kind === FailureKind.CONFLICT
            ? {...described, message: t('shareLink.replaceConflict')}
            : described
    } finally {
        shareBusy.value = false
    }
}

/**
 * Makes the page's first link.
 *
 * <p>A page carries no link until somebody asks for one, so the dialog opens on a page that has
 * none and this is the way out of it. Replacing nothing is what making the first one is.
 */
async function onCreateShareLink() {
    const page = sharePage.value
    if (!page) return
    shareBusy.value = true
    shareFailure.value = null
    try {
        shareLink.value = await replacePageShareLink(page.id, null)
    } catch (e) {
        const described = describeFailure(e, t)
        shareFailure.value = described.kind === FailureKind.REJECTED
            ? {...described, message: t('shareLink.createFailed')}
            : described
    } finally {
        shareBusy.value = false
    }
}

async function onSetLandingPage(page: StationPage) {
    const newLandingId = landingPageId.value === page.id ? null : page.id
    actionFailure.value = null
    try {
        await setLandingPage(newLandingId)
        landingPageId.value = newLandingId
    } catch (e) {
        actionFailure.value = describeFailure(e, t)
    }
}

function navigateToEdit(page: StationPage) {
    router.push({name: 'page-editor', params: {id: page.id}})
}

/**
 * Saves the order of the top level after a drag and shows it at once. A page under another page keeps its place
 * below its parent, so dragging one changes nothing.
 */
async function onReorder(fromIndex: number, toIndex: number) {
    const order = topLevelOrderAfterMove(entries.value, fromIndex, toIndex)
    if (!order) return
    const before = {pages: pages.value, sections: sections.value}
    const places = new Map(order.map((entry, index) => [entry.pageId ?? entry.section, index]))
    pages.value = pages.value.map(page => places.has(page.id) ? {...page, sortOrder: places.get(page.id)!} : page)
    sections.value = sections.value.map(section =>
        places.has(section.section) ? {...section, sortOrder: places.get(section.section)!} : section)
    if (await act(() => saveSiteOrder(order))) return
    pages.value = before.pages
    sections.value = before.sections
}

const renaming = ref<PublicSectionResponse | null>(null)
const renameFailure = ref<Failure | null>(null)

function openRename(entry: PublicSectionResponse) {
    renameFailure.value = null
    renaming.value = entry
}

async function onRename(entry: PublicSectionResponse, title: string) {
    renameFailure.value = null
    try {
        await renamePublicSection(entry.section, title)
    } catch (e) {
        renameFailure.value = describeFailure(e, t)
        return
    }
    renaming.value = null
    await reload()
}

async function onSetSectionShown(entry: PublicSectionResponse, shown: boolean) {
    await act(() => setPublicSectionShown(entry.section, shown))
}

</script>

<template>
    <ViewContent :title="t('pages.pages-list.title')" :subtitle="t('pages.pages-list.subtitle')">
        <PagesListContent
            v-model:show-create-modal="showCreateModal"
            v-model:new-title="newTitle"
            v-model:new-parent-id="newParentId"
            v-model:show-delete-modal="showDeleteModal"
            :can-edit="canEdit"
            :can-manage="canManage"
            :loading="loading"
            :failure="actionFailure ?? loadFailure"
            :entries="entries"
            :landing-page-id="landingPageId"
            :top-level-pages="topLevelPages"
            :delete-target="deleteTarget"
            @open-create="openCreateModal"
            @confirm-create="confirmCreate"
            @reorder="onReorder"
            @edit="navigateToEdit"
            @duplicate="onDuplicate"
            @change-visibility="(p: StationPage) => { visibilityPage = p; visibilityFailure = null }"
            @share-link="onShareLink"
            @set-landing="onSetLandingPage"
            @request-delete="requestDelete"
            @confirm-delete="confirmDelete"
            @rename-section="openRename"
            @set-section-shown="onSetSectionShown"
        />

        <RenamePublicSectionModal
            :entry="renaming"
            :failure="renameFailure"
            @save="onRename"
            @close="renaming = null"
        />

        <PageVisibilityModal
            :page="visibilityPage"
            :failure="visibilityFailure"
            @choose="onChooseVisibility"
            @close="visibilityPage = null"
        />

        <Modal v-model="shareOpen">
            <PageShareLinkBody
                :link="shareLink"
                :busy="shareBusy"
                :failure="shareFailure"
                @replace="onReplaceShareLink"
                @create="onCreateShareLink"
            />
        </Modal>
    </ViewContent>
</template>
