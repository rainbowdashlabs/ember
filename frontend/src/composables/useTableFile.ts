/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, ref, watch} from 'vue'
import {isSpreadsheet, readTableFile, type TableSheet} from '@/util/tableFile'

/**
 * The sheets of a picked file and the one chosen, for an import that reads CSV and spreadsheets alike.
 * The first sheet is chosen when a file is loaded; a CSV file has only that one.
 */
export function useTableFile() {
    const sheets = ref<TableSheet[]>([])
    const sheetName = ref('')
    const spreadsheet = ref(false)

    const sheetNames = computed(() => sheets.value.map(sheet => sheet.name))
    const csv = computed(() => sheets.value.find(sheet => sheet.name === sheetName.value)?.csv ?? '')

    /** Reads a picked file; a spreadsheet goes to the server once, whichever sheet is chosen later. */
    async function load(file: File) {
        clear()
        spreadsheet.value = isSpreadsheet(file.name)
        sheets.value = await readTableFile(file)
        sheetName.value = sheets.value[0]?.name ?? ''
    }

    function clear() {
        sheets.value = []
        sheetName.value = ''
        spreadsheet.value = false
    }

    /**
     * Runs a callback whenever the reader picks another sheet of the loaded file. Loading a file or
     * clearing it does not count, so the callback never sees the empty sheet in between.
     */
    function onSheetChange(callback: () => void) {
        watch(sheetName, (now, before) => {
            if (now && before && now !== before) callback()
        })
    }

    return {sheets, sheetName, sheetNames, spreadsheet, csv, load, clear, onSheetChange}
}
