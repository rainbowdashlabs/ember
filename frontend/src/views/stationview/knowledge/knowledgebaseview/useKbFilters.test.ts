/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {nextTick, ref} from 'vue'
import {describe, expect, it, vi} from 'vitest'
import {useKbFilters} from './useKbFilters'
import type {useKbBrowse} from './useKbBrowse'

vi.mock('@/api', () => ({knowledgeBase: {listTags: vi.fn()}}))
vi.mock('@/composables/useKbTagFilter', () => ({
    useKbTagFilter: () => ({
        fileMatchesTagFilter: () => true,
        folderHasTaggedDescendant: () => true,
        ensureFileTagsLoaded: () => Promise.resolve(),
        ensureTagScopeLoaded: () => Promise.resolve(),
    }),
}))

function shared(id: number, stationUid: string, viaGroups: string[]) {
    return {file: {id, name: `Datei ${id}`, description: ''}, stationName: stationUid, sourceStationUid: stationUid, viaGroups}
}

function filters() {
    const browse = {
        folders: ref([{id: 1, name: 'Eigener Ordner'}]),
        files: ref([{id: 2, name: 'Eigene Datei'}]),
        sharedFiles: ref([shared(10, 'nord', ['g-north']), shared(11, 'nord', []), shared(12, 'sued', ['g-north'])]),
        sharedFolders: ref([
            {id: 20, name: 'Ordner Nord', description: '', stationName: 'nord', sourceStationUid: 'nord', viaGroups: ['g-north']},
            {id: 21, name: 'Ordner Süd', description: '', stationName: 'sued', sourceStationUid: 'sued', viaGroups: []},
        ]),
    }
    return useKbFilters(browse as unknown as ReturnType<typeof useKbBrowse>)
}

/** The wiki narrows what partners share by station and by federation group. */
describe('useKbFilters', () => {
    it('keeps only what came through the chosen group and hides the station\'s own entries', () => {
        const kb = filters()

        kb.filterGroupUid.value = 'g-north'

        expect(kb.filteredSharedFiles.value.map(entry => entry.file.id)).toEqual([10, 12])
        expect(kb.filteredSharedFolders.value.map(folder => folder.id)).toEqual([20])
        expect(kb.filteredFolders.value).toEqual([])
        expect(kb.filteredFiles.value).toEqual([])
    })

    it('combines the group with the chosen station', () => {
        const kb = filters()

        kb.filterGroupUid.value = 'g-north'
        kb.filterStationId.value = 'sued'

        expect(kb.filteredSharedFiles.value.map(entry => entry.file.id)).toEqual([12])
        expect(kb.filteredSharedFolders.value).toEqual([])
    })

    it('drops the station filter once shared entries are hidden, so it cannot keep hiding the own ones', async () => {
        const kb = filters()
        kb.filterStationId.value = 'nord'

        kb.showFederated.value = false
        await nextTick()

        expect(kb.filterStationId.value).toBeNull()
        expect(kb.filteredFiles.value.map(file => file.id)).toEqual([2])
    })
})
