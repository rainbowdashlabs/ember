/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {computed, onMounted, type ComputedRef} from 'vue'
import {useI18n} from 'vue-i18n'
import type {RouteLocationRaw} from 'vue-router'
import {
    useMemberData, getMemberFirstName, getMemberLastName,
    type MemberDataSource, type RosterMember,
} from './useMemberData'
import {useSavedFilters} from './useSavedFilters'
import {useMemberListTabs} from './useMemberListTabs'
import {useAddressFilter} from './useAddressFilter'
import {cellFields, holdsAnswer, memberColumns, roleOf} from './memberColumns'
import {toCellValue} from '@/components/table/tableColumn'
import {useExport, type ExportColumn, type ExportFormatName} from '@/composables/useExport'
import {useDataTable} from '@/composables/useDataTable'
import {memberTable} from '@/api'
import type {ColumnChoice} from '@/api/memberTable'
import {presentFile} from '@/util/documentFile'
import type {ExportSeparator} from '@/util/exportFormat'
import {useMemberFilter} from '@/composables/useMemberFilter'
import {useRuleFilter, type RuleMatcher} from '@/components/memberrules/useRuleFilter'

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
    canExport: ComputedRef<boolean>
    canEdit: ComputedRef<boolean>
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
    /**
     * Whether the reader may only list members: the register's columns are left out, and an answer shows
     * wherever the server sent one, since it sends only the answers of members a question is asked of.
     */
    listsOnly?: boolean
    /**
     * Asks the server which members a rule matches. A list that names one filters by a rule; one that does not
     * keeps the filter by member types, groups and tags.
     */
    ruleMatch?: RuleMatcher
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
        members, fields, assignments, allGroups, allTags,
        memberRolesMap, memberGroupsMap, memberTagsMap, memberManagers,
        loading, error, failure, expandedId, overviewFields,
        getFieldValue, getFieldValueAsString, getMemberType, getMemberGroups, getMemberTags,
        toggleExpand, reload,
    } = useMemberData(port.source)

    const {activeTab, tabStates, currentTabState, tabs, tabScopedFields, isAskedOf} =
        useMemberListTabs(fields, assignments)

    const ruleFilter = port.ruleMatch ? useRuleFilter(port.ruleMatch) : null

    const {savedFilters, filterFailure, loadSavedFilters, saveCurrentFilter, applyFilter, deleteFilter, clearFilters} =
        useSavedFilters(tabStates, activeTab, ruleFilter
            ? {current: () => ruleFilter.rule.value, apply: rule => void ruleFilter.apply(rule, true)}
            : undefined)

    const {
        onFilter: onMemberFilter,
        applyFilter: applyMemberFilter,
    } = useMemberFilter(
        () => members.value,
        () => memberGroupsMap.value,
        () => memberTagsMap.value,
        () => allGroups.value,
        () => allTags.value,
    )

    const tabMembers = computed(() => {
        const onTab = activeTab.value === 'ALL'
            ? members.value
            : members.value.filter(m => getMemberType(m.id) === activeTab.value)
        const restricted = ruleFilter ? ruleFilter.keep(onTab) : applyMemberFilter(onTab)
        return port.keeps ? restricted.filter(port.keeps) : restricted
    })

    /**
     * Every member's answers as cells, read once per load rather than on every sort and filter. A
     * question not put to a member has no entry at all, which distinguishes it from one left open.
     */
    const answerCells = computed(() => new Map(members.value.map(member => {
        const role = roleOf(memberRolesMap.value.get(member.id) ?? [])
        const asked = cellFields(
          fields.value, !!port.listsOnly,
          fieldId => isAskedOf(fieldId, role),
          fieldId => getFieldValue(member.id, fieldId) !== '')
        return [member.id, new Map(asked.map(field => [field.id, toCellValue(getFieldValue(member.id, field.id))]))]
    })))

    const columns = computed(() => memberColumns(tabScopedFields.value, {
        t,
        groupsOf: getMemberGroups,
        tagsOf: getMemberTags,
        answerOf: (memberId, fieldId) => answerCells.value.get(memberId)?.get(fieldId) ?? null,
        stationLocalColumns: port.stationLocalColumns ?? true,
        registerColumns: !port.listsOnly,
    }))

    const table = useDataTable<RosterMember>({
        id: () => `${port.tableId}:${activeTab.value}`,
        rows: tabMembers,
        columns,
        rowKey: member => member.id,
        state: currentTabState,
        searchText: member => member.email ?? '',
    })

    useAddressFilter(loading, activeTab, table)

    const exportColumns = computed((): ExportColumn<RosterMember>[] => [
        {key: 'firstName', label: t('membersList.export.colFirstName'), value: getMemberFirstName},
        {key: 'lastName', label: t('membersList.export.colLastName'), value: getMemberLastName},
        {key: 'email', label: t('membersList.export.colEmail'), value: m => m.email ?? ''},
        {key: 'groups', label: t('membersList.export.colGroups'), value: m => getMemberGroups(m.id).join(', ')},
        ...tabScopedFields.value.filter(holdsAnswer).map(f => ({
            key: `field:${f.id}`,
            label: f.name ?? '',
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
        const chosen: ColumnChoice[] = [{kind: 'BUILTIN', key: 'name', fieldId: null}]
        for (const column of exportColumns.value) {
            if (!exporting.selectedColumns.value.has(column.key)) continue
            if (column.key === 'groups') chosen.push({kind: 'BUILTIN', key: 'groups', fieldId: null})
            if (column.key === 'email') chosen.push({kind: 'BUILTIN', key: 'email', fieldId: null})
            if (column.key.startsWith('field:')) {
                chosen.push({kind: 'PROFILE_FIELD', key: null, fieldId: Number(column.key.slice(6))})
            }
        }
        return chosen
    }

    /** Hands the export to whoever can make it: the sheet to the server, everything else to the screen. */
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

    /** The page a person's name leads to, or nothing where this reader has no such page. */
    function detailRouteOf(member: RosterMember): RouteLocationRaw | null {
        return port.routes.detail ? {name: port.routes.detail, params: {id: member.id}} : null
    }

    /** The page a person is edited on, or nothing where this reader has no such page. */
    function editRouteOf(member: RosterMember): RouteLocationRaw | null {
        return port.routes.edit ? {name: port.routes.edit, params: {id: member.id}} : null
    }

    onMounted(() => {
        loadSavedFilters()
    })

    return {
        members, fields, allGroups, allTags,
        memberRolesMap, memberManagers,
        loading, error, failure, expandedId, overviewFields,
        getFieldValue, toggleExpand, reload,
        activeTab, tabs, table, answerCells,
        isAskedOf,
        savedFilters, filterFailure, saveCurrentFilter, applyFilter, deleteFilter, clearFilters,
        onMemberFilter,
        ruleFilter,
        exporting, performExport,
        canExport: port.canExport,
        canEdit: port.canEdit,
        canGenerateDocuments: port.canGenerateDocuments ?? computed(() => false),
        detailRouteOf, editRouteOf,
    }
}

export type MemberListConfig = ReturnType<typeof useMemberListConfig>
