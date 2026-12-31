/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, onMounted, ref, type ComputedRef} from 'vue'
import {useI18n} from 'vue-i18n'
import type {RouteLocationRaw} from 'vue-router'
import {
    useMemberData, getMemberFirstName, getMemberLastName,
    type MemberDataSource, type RosterMember,
} from './useMemberData'
import {useSavedFilters} from './useSavedFilters'
import {useMemberListTabs} from './useMemberListTabs'
import {useAddressFilter} from './useAddressFilter'
import {useValueEditing} from './useValueEditing'
import {holdsAnswer, memberColumns} from './memberColumns'
import {toCellValue} from '@/components/table/tableColumn'
import {useExport, type ExportColumn, type ExportFormatName} from '@/composables/useExport'
import {countMatching, emptyTableState, useColumnChoices, useDataTable, type MatchCount} from '@/composables/useDataTable'
import type {MemberTableHeader, ProfileField, UpdateFields} from '@/api/generated/schema'
import {memberTable} from '@/api'
import type {ColumnChoice} from '@/api/memberTable'
import {presentFile} from '@/util/documentFile'
import {describeFailure, type Failure} from '@/util/failure'
import {shownFields} from '@/util/profileFields'
import type {ExportSeparator} from '@/util/exportFormat'
import {useRuleFilter, type RuleMatcher} from '@/components/memberrules/useRuleFilter'
import type {RuleCatalog} from '@/components/memberrules/ruleCatalog'

/**
 * Where a member list's people come from and what may be done with them.
 *
 * <p>A station lists its own roll and reaches its own member screens. An association lists across the
 * stations it governs and reaches its own. The table, the filters, the column picker and the export
 * are the same in both, so the difference between them lives here rather than in the panels.
 */
export interface MemberListPort {
    source: MemberDataSource
    /** Where a click on a row lands. A route the port does not name is an action not offered. */
    routes: {detail?: string; edit?: string}
    /** Whether the reader may export the list, where that is not read off {@link exportable}. */
    canExport?: ComputedRef<boolean>
    /**
     * Asks the server which columns the reader may export. A caretaker without the right to export members
     * has the names and the fields their groups look after, and somebody without either has none.
     */
    exportable?: () => Promise<MemberTableHeader[]>
    canEdit: ComputedRef<boolean>
    /** The reader's own membership, whose answers they change on their own profile and not as a caretaker. */
    ownMemberId?: number
    /** Asks the server which fields the reader writes of other members. Absent where answers are not edited in the list. */
    writableFields?: () => Promise<UpdateFields>
    /** Whether the members chosen for an export can also be handed to a run that generates documents. */
    canGenerateDocuments?: ComputedRef<boolean>
    /** The name of the file an export produces, without an extension. */
    exportFileName: string
    /**
     * Whether the server may draw this list's spreadsheet.
     *
     * <p>The endpoint that draws it answers to a station's own right to export its members, which a
     * reader on an association screen does not hold: they are granted the association's. Until there
     * is a route that answers to theirs, their spreadsheet is written here as it always was.
     */
    serverSpreadsheet?: boolean
    /** Names the list where its chosen columns are remembered, one set per tab. */
    tableId: string
    /**
     * Whether groups and tags are columns at all. They are a station's own, so across the stations of
     * an association most rows would have nothing under either.
     */
    stationLocalColumns?: boolean
    /** Whether the reader may only list members, which leaves the register's columns out. */
    listsOnly?: boolean
    /** Asks the server which members of this list a rule matches. */
    ruleMatch: RuleMatcher
    /** Loads what the rule builder offers, where the list offers less than a station's member list does. */
    ruleCatalog?: () => Promise<RuleCatalog>
    /** Narrows the people further than the tabs and filters do, such as to one station. */
    keeps?: (member: RosterMember) => boolean
}

/**
 * The member list, without its markup: loading, the scope tabs, the table with its search, column
 * filters and sort, the saved filters, the export and where a row leads.
 *
 * @param port where the people come from and what may be done with them
 */
export function useMemberListConfig(port: MemberListPort) {
    const {t} = useI18n()

    const {
        members, fields, assignments, memberManagers,
        loading, error, failure, expandedId, overviewFields,
        getFieldValue, getFieldValueAsString, getMemberType, getMemberGroups, getMemberTags,
        storedAnswer, keepAnswer, toggleExpand, reload,
    } = useMemberData(port.source)

    const {
        activeTab, tabStates, currentTabState, tabs: plainTabs,
        tabScopedFields, fieldsOfTab, audienceOf, isAskedOfMember,
    } = useMemberListTabs(fields, assignments, members)
    const columnChoicesOf = useColumnChoices()

    const ruleFilter = useRuleFilter(port.ruleMatch)

    const {savedFilters, filterFailure, loadSavedFilters, saveCurrentFilter, applyFilter, deleteFilter, clearFilters} =
        useSavedFilters(tabStates, activeTab, {
            current: () => ruleFilter.rule.value,
            apply: rule => void ruleFilter.apply(rule, true),
        })

    /** The people a tab holds before any filter: its kind of member, narrowed as the port narrows the list. */
    function membersOnTab(tab: string): RosterMember[] {
        const onTab = tab === 'ALL' ? members.value : members.value.filter(m => getMemberType(m.id) === tab)
        return port.keeps ? onTab.filter(port.keeps) : onTab
    }

    const tabMembers = computed(() => ruleFilter.keep(membersOnTab(activeTab.value)))

    /**
     * Every member's answers as cells, read once per load rather than on every sort and filter. A
     * question not put to a member, or hidden behind another answer of theirs, has no entry at all, which
     * distinguishes it from one left open.
     */
    const answerCells = computed(() => new Map(members.value.map(member => {
        const asked = fields.value.filter(field => isAskedOfMember(field.id, member))
        const shown = shownFields(asked, field => storedAnswer(member.id, field.id))
        return [member.id, new Map(shown.map(field => [field.id, toCellValue(getFieldValue(member.id, field.id))]))]
    })))

    function columnsOf(tabFields: ProfileField[]) {
        return memberColumns(tabFields, {
            t,
            groupsOf: getMemberGroups,
            tagsOf: getMemberTags,
            answerOf: (memberId, fieldId) => answerCells.value.get(memberId)?.get(fieldId) ?? null,
            audienceOf,
            stationLocalColumns: port.stationLocalColumns ?? true,
            registerColumns: !port.listsOnly,
        })
    }

    const columns = computed(() => columnsOf(tabScopedFields.value))

    const table = useDataTable<RosterMember>({
        id: () => `${port.tableId}:${activeTab.value}`,
        rows: tabMembers,
        columns,
        rowKey: member => member.id,
        state: currentTabState,
        searchText: member => member.email ?? '',
    })

    useAddressFilter(loading, activeTab, table)

    const yesNo = {yes: t('common.yes'), no: t('common.no')}

    /**
     * How many people a tab that is not open lets through: the rule, which stands on every tab, and the tab's own
     * search and column filters, counted as its table would. One count per tab, so typing into one tab's search
     * counts that tab alone.
     */
    const otherTabCounts = Object.fromEntries(plainTabs.value.map(tab => [tab.key, computed<MatchCount>(() => {
        const onTab = membersOnTab(tab.key)
        const counted = countMatching({
            rows: ruleFilter.keep(onTab),
            columns: columnsOf(fieldsOfTab(tab.key)),
            state: tabStates.value[tab.key] ?? emptyTableState('name'),
            choices: columnChoicesOf(`${port.tableId}:${tab.key}`),
        }, yesNo, member => member.email ?? '')
        return {passing: counted.passing, filtered: counted.filtered || ruleFilter.matched.value !== null}
    })]))

    /** The open tab's count, taken from its table, so the figure and the rows shown always agree. */
    const openTabCount = computed<MatchCount>(() => ({
        passing: table.rows.length,
        filtered: ruleFilter.matched.value !== null || table.search.trim() !== '' || table.standingFilters.size > 0,
    }))

    /** Each tab with how many people it holds and, where a filter stands on it, how many of them pass. */
    const tabs = computed(() => plainTabs.value.map(tab => {
        const total = membersOnTab(tab.key).length
        const count = tab.key === activeTab.value ? openTabCount.value : otherTabCounts[tab.key]?.value
        const shown = count?.filtered
            ? t('membersList.tabCountFiltered', {passing: count.passing, total})
            : String(total)
        return {...tab, count: shown}
    }))

    /** The keys of the columns the server lets the reader export, none until it answered. */
    const exportableKeys = ref<ReadonlySet<string>>(new Set())

    const canExport = computed(() => port.exportable ? exportableKeys.value.size > 0 : port.canExport?.value ?? false)

    /** Why it could not be read what the reader may export, without which the export is not offered. */
    const exportFailure = ref<Failure | null>(null)

    async function loadExportable() {
        try {
            const headers = await port.exportable?.() ?? []
            exportableKeys.value = new Set(headers.map(header => header.fieldId == null ? header.key ?? '' : `field:${header.fieldId}`))
        } catch (e) {
            exportFailure.value = {...describeFailure(e, t), message: t('membersList.export.unreadable')}
        }
    }

    const exportColumns = computed(() => port.exportable
        ? listedExportColumns.value.filter(column => exportableKeys.value.has(column.key))
        : listedExportColumns.value)

    const listedExportColumns = computed((): ExportColumn<RosterMember>[] => [
        {key: 'firstName', label: t('membersList.export.colFirstName'), value: getMemberFirstName},
        {key: 'lastName', label: t('membersList.export.colLastName'), value: getMemberLastName},
        {key: 'email', label: t('membersList.export.colEmail'), value: m => m.email ?? ''},
        {key: 'groups', label: t('membersList.export.colGroups'), value: m => getMemberGroups(m.id).join(', ')},
        ...tabScopedFields.value.filter(holdsAnswer).map(f => ({
            key: `field:${f.id}`,
            label: f.name ?? '',
            hint: audienceOf(f.id),
            value: (m: RosterMember) => getFieldValueAsString(m.id, f.id),
        })),
    ])

    const exporting = useExport({
        rows: () => table.rows,
        rowId: m => m.id,
        columns: () => exportColumns.value,
        fileName: port.exportFileName,
        defaultColumns: ['firstName', 'lastName', 'email'],
    })

    /**
     * The chosen columns as the server names them, for the sheet it renders.
     *
     * <p>The rest of the export is built here from what the screen is holding, which cannot produce a
     * PDF and has no business deciding what a reader may see. So that one asks the server, naming the
     * people and the columns and letting it cut them down to what this reader may actually read.
     */
    function chosenServerColumns(): ColumnChoice[] {
        return exportColumns.value
            .filter(column => exporting.selectedColumns.value.has(column.key))
            .map(column => column.key.startsWith('field:')
                ? {kind: 'PROFILE_FIELD', key: null, fieldId: Number(column.key.slice(6))}
                : {kind: 'BUILTIN', key: column.key, fieldId: null})
    }

    /**
     * Hands the export to whoever can make it.
     *
     * <p>A spreadsheet and a sheet are both drawn on the server from one set of columns, so the two
     * cannot show different things about the same people. The list of values stays here: it is
     * something to paste rather than a document, and it never leaves the browser.
     */
    async function performExport(format: ExportFormatName = 'csv', separator: ExportSeparator = 'semicolon') {
        if (format === 'values' || (format === 'csv' && port.serverSpreadsheet === false)) {
            await exporting.performExport(format)
            return
        }
        const memberIds = exporting.selectedRows.value.map(member => member.id)
        await presentFile(
            await memberTable.exportMemberTable(memberIds, chosenServerColumns(), format, separator))
        exporting.cancelExport()
    }

    const editing = useValueEditing({
        writableFields: port.writableFields, members: () => members.value, fields: () => fields.value,
        isAskedOfMember, storedAnswer, keepAnswer,
    })

    /** The fields of the open tab the reader writes. */
    const writableTabFields = computed(() => tabScopedFields.value.filter(editing.writesField))
    const writableColumnKeys = computed(() => writableTabFields.value.map(field => String(field.id)))

    const showsWritableColumn = computed(() =>
        table.visibleColumns.some(column => writableColumnKeys.value.includes(column.key)))

    /** Brings every field the reader writes into view, for a list that shows none of them yet. */
    function showWritableColumns() {
        table.setColumnsVisible(writableColumnKeys.value, true)
    }

    /** Starts editing the answers, which is one mode of the list and the export another. */
    function startEditing() {
        exporting.cancelExport()
        expandedId.value = null
        editing.start()
    }

    /** The page a person's name leads to, or nothing where this reader has no such page. */
    function detailRouteOf(member: RosterMember): RouteLocationRaw | null {
        return port.routes.detail ? {name: port.routes.detail, params: {id: member.id}} : null
    }

    /** Whether the reader changes something of a person: everything as an editor, or a field a group of theirs looks after. */
    function changesSomeOf(member: RosterMember): boolean {
        if (port.canEdit.value) return true
        return member.id !== port.ownMemberId && fields.value.some(field => editing.writesFieldOf(member, field))
    }

    /** The page a person is edited on, or nothing where this reader has no such page or may change nothing there. */
    function editRouteOf(member: RosterMember): RouteLocationRaw | null {
        return port.routes.edit && changesSomeOf(member) ? {name: port.routes.edit, params: {id: member.id}} : null
    }

    onMounted(() => {
        loadSavedFilters()
        void loadExportable()
        void editing.load()
    })

    return {
        members, fields, memberManagers,
        loading, error, failure, expandedId, overviewFields,
        getFieldValue, toggleExpand, reload,
        activeTab, tabs, table, answerCells,
        isAskedOfMember,
        savedFilters, filterFailure, saveCurrentFilter, applyFilter, deleteFilter, clearFilters,
        ruleFilter,
        ruleCatalog: port.ruleCatalog,
        exporting, performExport, exportFailure,
        editing, startEditing, writableTabFields, showsWritableColumn, showWritableColumns,
        canExport,
        canEdit: port.canEdit,
        canGenerateDocuments: port.canGenerateDocuments ?? computed(() => false),
        detailRouteOf, editRouteOf,
    }
}

export type MemberListConfig = ReturnType<typeof useMemberListConfig>
