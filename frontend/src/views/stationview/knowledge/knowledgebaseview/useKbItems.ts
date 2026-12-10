/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, type ComputedRef, type Ref} from 'vue'
import {useI18n} from 'vue-i18n'
import type {RouteLocationRaw} from 'vue-router'
import {knowledgeBase} from '@/api'
import {
    levelCovers,
    type FavouriteEntry,
    type SharedFileEntry,
    type SharedFolderEntry,
} from '@/api/knowledgeBase'
import {
    KbAccessLevel,
    KbFavouriteTarget,
    KbFileType,
    type KbFavourite,
    type KbFileSummary,
    type KbFolder,
    type SearchResultResponse,
} from '@/api/generated/schema'
import {fileIcon} from '@/util/kbFileIcon'
import {isPdfExportable} from '@/util/kbFileExport'
import type {KbFavourites} from '@/composables/useKbFavourites'

function fileEntry(id: number): FavouriteEntry {
    return {target: KbFavouriteTarget.FILE, entryId: id}
}

function folderEntry(id: number): FavouriteEntry {
    return {target: KbFavouriteTarget.FOLDER, entryId: id}
}

function partnerEntry(
    target: typeof KbFavouriteTarget.PARTNER_FILE | typeof KbFavouriteTarget.PARTNER_FOLDER,
    partnerStationUid: string,
    id: number,
): FavouriteEntry {
    return {target, entryId: id, partnerStationUid}
}
/**
 * The kinds of file a tile shows a picture of: a photograph scaled down, a PDF by its first page.
 *
 * <p>Read off the kind rather than the stored type, because a folder's listing carries the kind of
 * each file and not its type. Asked of a type the listing never sends, every tile concluded it had
 * no picture and none was ever requested.
 */
export const PICTURED_TYPES: ReadonlySet<string> = new Set([KbFileType.IMAGE, KbFileType.PDF])

/** What a member uploaded as a file, rather than wrote, embedded or linked. */
const UPLOADED_TYPES: ReadonlySet<string> = new Set([
    KbFileType.PDF,
    KbFileType.IMAGE,
    KbFileType.PRESENTATION,
    KbFileType.OTHER,
])

/**
 * One thing a reader can do to an item, rendered as an icon button wherever the item appears.
 */
export interface KbItemAction {
    key: string
    icon: string[]
    label: string
    /** Only shown while the item is hovered. Destructive and administrative actions use this. */
    onHover: boolean
    /** Styling for the standalone button an action gets when it is the only one. */
    class?: string
    /** Styling for the icon of the menu entry an action gets when it shares the item with others. */
    iconClass?: string
    run: (event?: MouseEvent) => void
}

/**
 * A single entry of the knowledge base, whatever it happens to be underneath: the virtual
 * favourites folder, a folder, a file of this station, or a file a partner station shares.
 *
 * The browse grid, the browse list and the search results all render this one shape. They differ
 * in how they lay it out and nothing else - which is what stops a variant from quietly losing the
 * behaviour the others have.
 */
export interface KbItem {
    key: string
    icon: string[]
    iconClass: string
    /** Folder images are served from an authenticated URL; the icon is the fallback. */
    imageUrl?: string
    /**
     * A picture of the file itself, drawn across the top of its tile. Served from an authenticated
     * URL that answers 404 where no picture could be made, and the icon takes its place then.
     */
    picture?: string
    /**
     * The addresses above are open to anybody, so a plain image fetches them rather than the
     * reader's session. Set where the entry comes from the public wiki, where there is no session.
     */
    publicImages?: boolean
    title: string
    description?: string
    /** The column the list view shows between description and date. */
    typeLabel: string
    updatedAt?: string
    /** Name of the partner station serving the item, for items that are not ours. */
    stationName?: string
    /** The federation groups a partner's item reached the station through. */
    viaGroups?: string[]
    restricted: boolean
    favourite: boolean
    /**
     * How far this entry reaches beyond the reader: on the public wiki, or shared without being open to
     * everyone here. Undefined when it is simply the station's own.
     */
    shared?: 'public' | 'federated' | 'narrow'
    /** Set when a grant holds the reader below what their station permission would allow. */
    levelLabel?: string
    /** A short line the grid shows under the title, used by the favourites folder. */
    countLabel?: string
    /** Rich text the search results show under the title. */
    snippet?: string
    /**
     * Where the entry leads, given as an address so the tile can be the link it is. Absent when the
     * entry cannot be opened, which also removes the pointer cursor.
     */
    to?: RouteLocationRaw | null
    actions: KbItemAction[]
}

interface KbItemHandlers {
    folderPage: (id: number) => RouteLocationRaw
    filePage: (file: Pick<KbFileSummary, 'id'>) => RouteLocationRaw
    federatedFilePage: (stationUid: string, fileId: number) => RouteLocationRaw
    favouritesPage: () => RouteLocationRaw
    editFolder: (folder: KbFolder) => void
    shareFolder: (folder: KbFolder) => void
    moveFolder: (folder: KbFolder) => void
    deleteFolder: (folder: KbFolder) => void
    editFile: (file: KbFileSummary) => void
    shareFile: (file: KbFileSummary) => void
    moveFile: (file: KbFileSummary) => void
    deleteFile: (file: KbFileSummary) => void
    exportFilePdf: (file: KbFileSummary) => void
    downloadFile: (file: KbFileSummary) => void
    copySharedFile: (stationUid: string, id: number) => void
    sharedFolderPage: (stationUid: string, folderId: number) => RouteLocationRaw
    toggleFavourite: (entry: FavouriteEntry, event?: MouseEvent) => void
}

interface KbItemSources {
    folders: Ref<KbFolder[]>
    files: Ref<KbFileSummary[]>
    sharedFiles: Ref<SharedFileEntry[]>
    sharedFolders: Ref<SharedFolderEntry[]>
    /** The entries standing on the public wiki, keyed the way the browse keys them. */
    publicIds: Ref<Set<number>>
    /** The entries every partner station reads, which is not the same as nobody outside reading them. */
    federatedIds: Ref<Set<number>>
    /** The entries shared beyond this station without being open to everyone in it. */
    narrowIds: Ref<Set<number>>
    folderKey: (id: number) => number
    fileKey: (id: number) => number
    favourites: Pick<KbFavourites, 'favourites' | 'isFavourite'>
    currentFolder: Ref<KbFolder | null>
    isFavouritesView: Ref<boolean>
    canManage: Ref<boolean>
    /** What the reader may do with each folder, as the browse listing reported it. */
    folderLevels: Ref<Record<number, KbAccessLevel>>
    /** What the reader may do with each file, as the browse listing reported it. */
    fileLevels: Ref<Record<number, KbAccessLevel>>
}

/**
 * The word naming what a file is, which every entry of the wiki carries wherever it is drawn.
 */
export function useKbFileTypeLabel() {
    const {t} = useI18n()

    return function fileTypeLabel(fileType: string | undefined): string {
        switch (fileType) {
            case KbFileType.MARKDOWN:
                return t('kb.typeArticle')
            case KbFileType.PDF:
                return 'PDF'
            case KbFileType.TEXT:
                return t('kb.typeText')
            case KbFileType.IMAGE:
                return t('kb.typeImage')
            case KbFileType.YOUTUBE:
                return 'YouTube'
            case KbFileType.LINK:
                return t('kb.typeLink')
            case KbFileType.PRESENTATION:
                return t('kb.typePresentation')
            default:
                return t('kb.typeFile')
        }
    }
}

/**
 * Builds the browse entries and the search entries from the raw lists, attaching to each the
 * actions its kind allows. This is the only place that decides what an entry can do.
 */
export function useKbItems(sources: KbItemSources, handlers: KbItemHandlers) {
    const {t} = useI18n()
    const fileTypeLabel = useKbFileTypeLabel()

    /**
     * The badge naming the level an entry leaves the reader with. Only someone whose station
     * permission would let them edit gets it: for everyone else read-only is the normal state and
     * marking it on every entry shows nothing, while for an editor it is the reason the edit action
     * is missing.
     */
    function levelLabel(level: KbAccessLevel | undefined): string | undefined {
        if (!sources.canManage.value) return undefined
        if (levelCovers(level, KbAccessLevel.WRITE)) return undefined
        return t('kb.accessLevels.read')
    }

    function pdfAction(file: KbFileSummary, onHover: boolean): KbItemAction[] {
        if (!isPdfExportable(file.fileType)) return []
        return [{
            key: 'pdf',
            icon: ['fas', 'file-pdf'],
            label: t('kb.downloadPdf'),
            onHover,
            run: () => handlers.exportFilePdf(file),
        }]
    }

    /**
     * Taking an uploaded file away as it was uploaded. A written article offers its PDF instead,
     * and a video or a link has no file to take.
     */
    function downloadAction(file: KbFileSummary): KbItemAction[] {
        if (!UPLOADED_TYPES.has(file.fileType)) return []
        return [{
            key: 'download',
            icon: ['fas', 'download'],
            label: t('kb.downloadFile'),
            onHover: true,
            run: () => handlers.downloadFile(file),
        }]
    }

    /** Marking an entry as a favourite, or taking the mark off one that has it. */
    function favouriteAction(entry: FavouriteEntry): KbItemAction {
        const marked = sources.favourites.isFavourite(entry)
        return {
            key: 'favourite',
            icon: ['fas', 'star'],
            label: marked ? t('kb.removeFavourite') : t('kb.addFavourite'),
            onHover: true,
            class: marked ? '!text-yellow-500' : undefined,
            iconClass: marked ? 'text-yellow-500' : undefined,
            run: (event) => handlers.toggleFavourite(entry, event),
        }
    }

    function fileActions(file: KbFileSummary): KbItemAction[] {
        const actions: KbItemAction[] = [
            ...pdfAction(file, true),
            ...downloadAction(file),
            favouriteAction(fileEntry(file.id)),
        ]
        const level = sources.fileLevels.value[file.id]
        if (sources.canManage.value && levelCovers(level, KbAccessLevel.WRITE)) {
            actions.push({
                key: 'edit',
                icon: ['fas', 'pen'],
                label: t('kb.editFile'),
                onHover: true,
                class: 'text-info-accent hover:bg-info/15 dark:text-info',
                iconClass: 'text-info-accent dark:text-info',
                run: () => handlers.editFile(file),
            })
            actions.push({
                key: 'share',
                icon: ['fas', 'eye'],
                label: t('kb.share'),
                onHover: true,
                run: () => handlers.shareFile(file),
            })
        }
        if (sources.canManage.value && levelCovers(level, KbAccessLevel.MANAGE)) {
            actions.push({
                key: 'move',
                icon: ['fas', 'arrow-right-arrow-left'],
                label: t('kb.move'),
                onHover: true,
                run: () => handlers.moveFile(file),
            })
            actions.push({
                key: 'delete',
                icon: ['fas', 'trash'],
                label: t('kb.deleteFile'),
                onHover: true,
                class: 'text-error hover:bg-error/15',
                iconClass: 'text-error',
                run: () => handlers.deleteFile(file),
            })
        }
        return actions
    }

    function toFileItem(file: KbFileSummary): KbItem {
        return {
            key: 'file-' + file.id,
            icon: fileIcon(file),
            iconClass: 'text-[var(--color-primary)]',
            picture: PICTURED_TYPES.has(file.fileType) ? knowledgeBase.filePictureUrl(file.id) : undefined,
            title: file.name,
            description: file.description || undefined,
            typeLabel: fileTypeLabel(file.fileType),
            updatedAt: file.updatedAt,
            restricted: file.restricted === true,
            favourite: sources.favourites.isFavourite(fileEntry(file.id)),
            shared: reachOf(sources.fileKey(file.id)),
            levelLabel: levelLabel(sources.fileLevels.value[file.id]),
            to: handlers.filePage(file),
            actions: fileActions(file),
        }
    }

    /**
     * A folder a partner shares, drawn as any other folder and opened the same way. What is inside it
     * belongs to the partner, so opening it addresses the partner's station along with the folder.
     */
    /**
     * Which eye a tile carries, if any. Green wins where both would apply: an entry on the public wiki is
     * public whatever else narrows it inside the station.
     */
    function reachOf(key: number): 'public' | 'federated' | 'narrow' | undefined {
        if (sources.publicIds.value.has(key)) return 'public'
        if (sources.narrowIds.value.has(key)) return 'narrow'
        if (sources.federatedIds.value.has(key)) return 'federated'
        return undefined
    }

    function toSharedFolderItem(shared: SharedFolderEntry): KbItem {
        const stationUid = shared.sourceStationUid
        const entry = stationUid ? partnerEntry(KbFavouriteTarget.PARTNER_FOLDER, stationUid, shared.id) : null
        return {
            key: 'shared-folder-' + stationUid + '-' + shared.id,
            icon: ['fas', 'folder'],
            iconClass: 'text-[var(--color-primary-accent)]',
            title: shared.name,
            description: shared.description || undefined,
            typeLabel: t('kb.typeFolder'),
            stationName: shared.stationName,
            viaGroups: shared.viaGroups,
            restricted: false,
            favourite: entry ? sources.favourites.isFavourite(entry) : false,
            to: stationUid ? handlers.sharedFolderPage(stationUid, shared.id) : undefined,
            actions: entry ? [favouriteAction(entry)] : [],
        }
    }

    function toSharedItem(shared: SharedFileEntry): KbItem {
        const stationUid = shared.sourceStationUid
        const entry = stationUid ? partnerEntry(KbFavouriteTarget.PARTNER_FILE, stationUid, shared.file.id) : null
        return {
            key: 'shared-' + stationUid + '-' + shared.file.id,
            icon: fileIcon(shared.file),
            iconClass: 'text-[var(--color-primary)]',
            title: shared.file.name,
            description: shared.file.description || undefined,
            typeLabel: fileTypeLabel(shared.file.fileType),
            stationName: shared.stationName,
            viaGroups: shared.viaGroups,
            restricted: false,
            favourite: entry ? sources.favourites.isFavourite(entry) : false,
            to: stationUid ? handlers.federatedFilePage(stationUid, shared.file.id) : undefined,
            actions: [
                ...(stationUid ? [{
                    key: 'copy',
                    icon: ['fas', 'copy'],
                    label: t('federation.copyToStation'),
                    onHover: true,
                    run: () => handlers.copySharedFile(stationUid, shared.file.id),
                }] : []),
                ...(entry ? [favouriteAction(entry)] : []),
            ],
        }
    }

    /**
     * A tile of the favourites view, drawn from the favourite itself: this station's entries under
     * their current name, a partner's under the name the partner last gave, and each opened the way
     * it opens from its own listing.
     */
    function toFavouriteItem(favourite: KbFavourite): KbItem {
        const folder = favourite.target === KbFavouriteTarget.FOLDER
            || favourite.target === KbFavouriteTarget.PARTNER_FOLDER
        const fileType = favourite.fileType ?? undefined
        const pictured = favourite.target === KbFavouriteTarget.FILE && PICTURED_TYPES.has(favourite.fileType ?? '')
        return {
            key: 'favourite-' + favourite.id,
            icon: folder ? ['fas', 'folder'] : fileIcon({fileType}),
            iconClass: folder ? 'text-[var(--color-primary-accent)]' : 'text-[var(--color-primary)]',
            picture: pictured ? knowledgeBase.filePictureUrl(favourite.entryId) : undefined,
            title: favourite.title,
            typeLabel: folder ? t('kb.typeFolder') : fileTypeLabel(fileType),
            stationName: favourite.stationName ?? undefined,
            restricted: false,
            favourite: true,
            to: favouritePage(favourite),
            actions: [favouriteAction(favourite)],
        }
    }

    function favouritePage(favourite: KbFavourite): RouteLocationRaw | undefined {
        const partner = favourite.partnerStationUid
        switch (favourite.target) {
            case KbFavouriteTarget.FILE:
                return handlers.filePage({id: favourite.entryId})
            case KbFavouriteTarget.FOLDER:
                return handlers.folderPage(favourite.entryId)
            case KbFavouriteTarget.PARTNER_FILE:
                return partner ? handlers.federatedFilePage(partner, favourite.entryId) : undefined
            case KbFavouriteTarget.PARTNER_FOLDER:
                return partner ? handlers.sharedFolderPage(partner, favourite.entryId) : undefined
        }
    }

    /** The favourites view lists folders before files, the way every folder does. */
    const favouriteItems = computed<KbItem[]>(() => {
        const all = sources.favourites.favourites.value
        const isFolder = (favourite: KbFavourite) => favourite.target === KbFavouriteTarget.FOLDER
            || favourite.target === KbFavouriteTarget.PARTNER_FOLDER
        return [...all.filter(isFolder), ...all.filter(favourite => !isFolder(favourite))].map(toFavouriteItem)
    })

    /**
     * Editing needs write, deleting needs manage - the same levels the server enforces, so the
     * listing offers exactly the actions that will be accepted.
     */
    function folderActions(folder: KbFolder): KbItemAction[] {
        if (!sources.canManage.value) return []
        const level = sources.folderLevels.value[folder.id]
        const actions: KbItemAction[] = []
        if (levelCovers(level, KbAccessLevel.WRITE)) {
            actions.push({
                key: 'edit',
                icon: ['fas', 'pen'],
                label: t('kb.editFolder'),
                onHover: true,
                class: 'text-info-accent hover:bg-info/15 dark:text-info',
                iconClass: 'text-info-accent dark:text-info',
                run: () => handlers.editFolder(folder),
            })
            actions.push({
                key: 'share',
                icon: ['fas', 'eye'],
                label: t('kb.share'),
                onHover: true,
                run: () => handlers.shareFolder(folder),
            })
        }
        if (levelCovers(level, KbAccessLevel.MANAGE)) {
            actions.push({
                key: 'move',
                icon: ['fas', 'arrow-right-arrow-left'],
                label: t('kb.move'),
                onHover: true,
                run: () => handlers.moveFolder(folder),
            })
            actions.push({
                key: 'delete',
                icon: ['fas', 'trash'],
                label: t('kb.deleteFolder'),
                onHover: true,
                class: 'text-error hover:bg-error/15',
                iconClass: 'text-error',
                run: () => handlers.deleteFolder(folder),
            })
        }
        return actions
    }

    function toFolderItem(folder: KbFolder): KbItem {
        return {
            key: 'folder-' + folder.id,
            icon: ['fas', 'folder'],
            iconClass: 'text-[var(--color-primary-accent)]',
            imageUrl: folder.iconUrl ? knowledgeBase.folderIconUrl(folder.id) : undefined,
            title: folder.name,
            description: folder.description || undefined,
            typeLabel: t('kb.typeFolder'),
            shared: reachOf(sources.folderKey(folder.id)),
            updatedAt: folder.updatedAt,
            restricted: folder.restricted === true,
            favourite: sources.favourites.isFavourite(folderEntry(folder.id)),
            levelLabel: levelLabel(sources.folderLevels.value[folder.id]),
            to: handlers.folderPage(folder.id),
            actions: [favouriteAction(folderEntry(folder.id)), ...folderActions(folder)],
        }
    }

    const favouritesItem = computed<KbItem | null>(() => {
        const count = sources.favourites.favourites.value.length
        const showFavouritesFolder = !sources.currentFolder.value
            && !sources.isFavouritesView.value
            && count > 0
        if (!showFavouritesFolder) return null
        return {
            key: 'favourites',
            icon: ['fas', 'star'],
            iconClass: 'text-yellow-500',
            title: t('kb.favourites'),
            typeLabel: t('kb.typeFolder'),
            restricted: false,
            favourite: false,
            countLabel: t('kb.entryCount', {count}),
            to: handlers.favouritesPage(),
            actions: [],
        }
    })

    const items: ComputedRef<KbItem[]> = computed(() => {
        if (sources.isFavouritesView.value) return favouriteItems.value
        const result: KbItem[] = []
        if (favouritesItem.value) result.push(favouritesItem.value)
        result.push(...sources.folders.value.map(toFolderItem))
        result.push(...sources.sharedFolders.value.map(toSharedFolderItem))
        result.push(...sources.files.value.map(toFileItem))
        result.push(...sources.sharedFiles.value.map(toSharedItem))
        return result
    })

    /**
     * Maps search hits onto the same shape. A hit from a partner station carries its snippet and
     * a copy action; a local hit offers the export and nothing else, because a hit is reached
     * without walking the folders whose levels decide what may be done to it.
     */
    function toSearchItems(results: SearchResultResponse[]): KbItem[] {
        return results.map((result) => {
            const stationUid = result.sourceStationUid
            if (!stationUid) {
                return {
                    ...toFileItem(result.file),
                    key: 'search-local-' + result.file.id,
                    snippet: result.snippet || undefined,
                    actions: pdfAction(result.file, false),
                }
            }
            return {
                key: 'search-' + stationUid + '-' + result.file.id,
                icon: fileIcon(result.file),
                iconClass: 'text-[var(--color-primary)]',
                title: result.file.name,
                description: result.file.description || undefined,
                typeLabel: fileTypeLabel(result.file.fileType),
                snippet: result.snippet || undefined,
                stationName: result.stationName ?? undefined,
                viaGroups: result.viaGroups,
                restricted: false,
                favourite: false,
                to: handlers.federatedFilePage(stationUid, result.file.id),
                actions: [
                    {
                        key: 'copy',
                        icon: ['fas', 'copy'],
                        label: t('federation.copyToStation'),
                        onHover: false,
                        run: () => handlers.copySharedFile(stationUid, result.file.id),
                    },
                ],
            }
        })
    }

    return {items, toSearchItems}
}
