/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import type {RouteLocationRaw} from 'vue-router'
import EmptyState from '@/components/feedback/EmptyState.vue'
import QuestionValueDisplay from '@/components/display/QuestionValueDisplay.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import RecordTable from '@/components/table/RecordTable.vue'
import RowLink from '@/components/navigation/RowLink.vue'
import SwatchLegend from '@/components/display/SwatchLegend.vue'
import {useBreakpoint} from '@/composables/useBreakpoint'
import type {CellValue} from '@/components/table/tableColumn'
import type {MemberWithName, ProfileField} from '@/api/generated/schema'
import {memberDisplayName, type RosterMember} from './useMemberData'
import MemberExpansion from './MemberExpansion.vue'
import NotAskedMark from './NotAskedMark.vue'
import ValueCell from './ValueCell.vue'
import MemberNameCell from './MemberNameCell.vue'
import MemberRowLead from './MemberRowLead.vue'
import MemberTypeBadge from './MemberTypeBadge.vue'
import {useMemberRowExtras} from './memberRowExtras'
import type {MemberListConfig} from './useMemberListConfig'

/**
 * The member list's table. A press on a row opens it up to show the person's overview and who
 * manages them, or ticks it while choosing whom to export. While values are edited, the answers the reader
 * writes are boxes and a press on a row does nothing.
 */
const props = defineProps<{
  config: MemberListConfig
}>()

const emit = defineEmits<{
  resendSetup: [member: RosterMember]
}>()

const {t} = useI18n()
const extras = useMemberRowExtras()
const {isMobile} = useBreakpoint()

const c = props.config
const table = c.table
const exporting = c.exporting
const editing = c.editing

const exportMode = computed(() => exporting.exportMode.value)
const fieldsById = computed(() => new Map(c.fields.value.map(field => [String(field.id), field])))

/** The columns a box in view hangs on, whose answers open and close it. */
const conditionColumns = computed(() => new Set(table.visibleColumns
    .map(column => fieldsById.value.get(column.key))
    .filter(field => field !== undefined && editing.writesField(field))
    .map(field => String(field?.shownIfFieldId))))

function drawnWhileEditing(columnKey: string): boolean {
  return fieldsById.value.has(columnKey) || table.hasFilter(columnKey)
}

/**
 * Every column that shows. While editing, the profile fields stay, those the reader only reads among them, and the
 * other columns make room, so the boxes are at hand. A field a box hangs on is drawn even where it was not chosen,
 * and a column with a filter stays, or nothing would show why rows are missing.
 */
const drawnColumns = computed(() => {
  if (!editing.active.value) return table.visibleColumns
  const shown = new Set(table.visibleColumns.map(column => column.key))
  return table.columns.filter(column => conditionColumns.value.has(column.key)
      || (shown.has(column.key) && (column.pinned || drawnWhileEditing(column.key))))
})

/** The questions that show as columns, which are the ones whose cells draw an answer. */
const shownFields = computed(() => drawnColumns.value
    .map(column => fieldsById.value.get(column.key))
    .filter((field): field is ProfileField => field !== undefined))

/** Whether rows are ticked, for an export or to set one value for all of them. */
const ticking = computed(() => exportMode.value || editing.active.value)

const tickedIds = computed(() => editing.active.value ? editing.ticked.value : exporting.selectedIds.value)

const allTicked = computed(() => table.rows.length > 0 && table.rows.every(member => tickedIds.value.has(member.id)))

function toggleTick(member: RosterMember) {
  if (editing.active.value) editing.toggleTick(member.id)
  else exporting.toggleRow(member.id)
}

function toggleAllTicks() {
  if (editing.active.value) editing.toggleTicks(table.rows.map(member => member.id))
  else exporting.toggleAllRows()
}

/** Whether a cell on screen is marked as not asked, which the legend under the table then explains. */
const marksNotAsked = computed(() => !isMobile.value
    && shownFields.value.some(field => table.rows.some(member => !answersOf(member)?.has(field.id))))

function overviewFieldsOf(memberId: number): ProfileField[] {
  return c.overviewFields.value.filter(field => c.answerCells.value.get(memberId)?.has(field.id))
}

function managerName(manager: MemberWithName): string {
  const known = c.members.value.find(member => member.id === manager.id)
  return known ? memberDisplayName(known) : `#${manager.id}`
}

function answersOf(member: RosterMember): ReadonlyMap<number, CellValue> | undefined {
  return c.answerCells.value.get(member.id)
}

/** Whether a cell shows an answer, which it does not where a change not saved yet hides its field. */
function showsAnswer(member: RosterMember, field: ProfileField): boolean {
  if (editing.active.value && editing.hides(member, field.id)) return false
  return answersOf(member)?.has(field.id) ?? false
}

function rowClass(member: RosterMember): string {
  if (ticking.value) return tickedIds.value.has(member.id) ? 'bg-primary/5' : ''
  return c.expandedId.value === member.id ? 'bg-bg-light-accent/30 dark:bg-bg-dark-accent/30' : ''
}

/**
 * Where a person's name leads: their own page, unless the list is choosing whom to export or this
 * reader may not reach that person at all.
 */
function namePageOf(member: RosterMember): RouteLocationRaw | null {
  if (exportMode.value || extras.blockedReason(member.id)) return null
  return c.detailRouteOf(member)
}

function onRowClick(member: RosterMember) {
  if (exportMode.value) exporting.toggleRow(member.id)
  else c.toggleExpand(member)
}
</script>

<template>
  <RecordTable
      :clickable="!editing.active.value" :drawn-columns="drawnColumns" :row-class="rowClass" :table="table"
      row-test-id="member-row" test-id="member-table" @row-click="onRowClick"
  >
    <template #lead-head>
      <CheckboxInput v-if="ticking" :model-value="allTicked" data-testid="member-select-all" @update:model-value="toggleAllTicks"/>
    </template>
    <template #lead="{row}">
      <MemberRowLead
          :ticking="ticking"
          :member="row"
          :selected="tickedIds.has(row.id)"
          :detail-to="c.detailRouteOf(row)"
          :edit-to="c.editRouteOf(row)"
          @toggle-select="toggleTick(row)"
      />
    </template>
    <template #cell-name="{row}">
      <RowLink :to="namePageOf(row)">
        <MemberNameCell :can-edit="c.canEdit.value" :member="row" @resend-setup="emit('resendSetup', row)"/>
      </RowLink>
    </template>
    <template #cell-userType="{row}">
      <MemberTypeBadge :user-type="row.userType"/>
    </template>
    <template v-for="field in shownFields" :key="field.id" #[`cell-${field.id}`]="{row}">
      <ValueCell
          v-if="editing.active.value && editing.canWrite(row, field)"
          :changed="editing.isChanged(row.id, field.id)"
          :field="field"
          :member-name="memberDisplayName(row)"
          :model-value="editing.valueOf(row.id, field.id)"
          :problem="editing.problemOf(row.id, field.id)"
          @update:model-value="editing.change(row.id, field, $event)"
      />
      <QuestionValueDisplay v-else-if="showsAnswer(row, field)" :config="field.config" :field-type="field.fieldType" :value="answersOf(row)?.get(field.id)"/>
      <NotAskedMark v-else/>
    </template>
    <template #after-row="{row, span}">
      <MemberExpansion
          v-if="!exportMode && c.expandedId.value === row.id"
          :col-span="span"
          :get-field-value-for="c.getFieldValue"
          :get-overview-fields-for="overviewFieldsOf"
          :manager-name="managerName"
          :managers="c.memberManagers.value.get(row.id) ?? []"
          :member="row"
          :overview-fields="overviewFieldsOf(row.id)"
      />
    </template>
    <template #empty>
      <EmptyState>{{ t('membersList.empty') }}</EmptyState>
    </template>
  </RecordTable>
  <SwatchLegend v-if="marksNotAsked" :entries="[{label: t('membersList.notAsked'), swatch: '', hatched: true}]"/>
</template>
