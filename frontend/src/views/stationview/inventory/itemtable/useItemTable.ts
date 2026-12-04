/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import { computed, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import {fieldBooleanLabels, listFields} from '@/api/inventoryFields'
import {inventoryItemTags} from '@/api/inventoryTags'
import type {
    InventoryFieldDefinition,
    InventoryItem,
    InventoryItemMetadata,
    InventorySize,
} from '@/api/generated/schema'
import {ColumnTypes, toCellValue, type CellValue, type TableColumn} from '@/components/table/tableColumn'
import { useDataTable } from '@/composables/useDataTable'
import {itemOwnerOptions} from '@/util/inventoryType'
import { parseItemMetadata } from '../detailview/itemMetadata'

export interface ItemTableOptions {
  inventoryId: () => number
  items: () => InventoryItem[]
  sizes: () => InventorySize[]
  hasSizes: () => boolean
  isMixed: () => boolean
  sizeLabel: (item: InventoryItem) => string
  assignedName: (item: InventoryItem) => string
  /** The name of the kind a piece is sorted into, empty where it has none. */
  artName?: (item: InventoryItem) => string
  /** Whether another piece carries the same id where ids are to be unique, which the list marks. */
  hasDuplicateId?: (item: InventoryItem) => boolean
}

export const FIELD_PREFIX = 'field:'

/** How narrowly a field is defined: the whole inventory, one kind, or one single piece. */
function levelOf(def: InventoryFieldDefinition): number {
  if (def.itemId != null) return 2
  if (def.artId != null) return 1
  return 0
}

/** Whether the field is defined at all for the piece: for its inventory, its kind or itself. */
function definedFor(def: InventoryFieldDefinition, item: InventoryItem): boolean {
  if (def.itemId != null) return def.itemId === item.id
  if (def.artId != null) return def.artId === (item.artId ?? null)
  return true
}

/**
 * Whether the field is the one that describes the piece under its key: defined for the piece, and
 * no narrower field of the same key defined for it too. The rule the backend lays a piece out by; it
 * mirrors {@code InventoryFieldDefinitionService.describing}, and the list's cells are the one place
 * the screens apply it themselves.
 *
 * @param def  the field asked about
 * @param item the piece
 * @param defs every field of the inventory
 */
export function describesPiece(
    def: InventoryFieldDefinition,
    item: InventoryItem,
    defs: readonly InventoryFieldDefinition[],
): boolean {
  if (!definedFor(def, item)) return false
  return !defs.some(other => other.key === def.key && levelOf(other) > levelOf(def) && definedFor(other, item))
}

/**
 * The column key of a field. A field of the whole inventory keeps the key it always had, so a
 * remembered column choice still holds; a kind's field carries its kind, since the same key may be
 * defined for several kinds.
 */
export function fieldColumnKey(def: InventoryFieldDefinition): string {
  if (def.artId != null) return `${FIELD_PREFIX}art:${def.artId}:${def.key}`
  return FIELD_PREFIX + def.key
}

/** What the holder column can be narrowed to: who holds a piece, and whether it is put away. */
const HOLDING = {
  ASSIGNED: 'assigned',
  NOT_ASSIGNED: 'notAssigned',
  STORED: 'stored',
  NOT_STORED: 'notStored',
} as const

/**
 * The pieces of one inventory as a table: its fixed columns, one per custom field, and the tags
 * where anything wears one.
 *
 * <p>A field of a kind is a column of its own, named after the kind, and empty for the pieces of
 * other kinds; a field of a single piece is no column and shows on that piece's page. A cell shows a value only where its field is the
 * one that describes the piece, so a value left behind by a kind the piece no longer has stays off
 * the list as it stays off the piece's form.
 *
 * <p>The fields declare what they hold, so a date field filters by day, a choice by its options and a
 * number by a range, without anybody wiring that per field.
 *
 * <p>The search finds a piece by its kind and its tags as well, whether or not their columns are
 * shown, since that is how a drawer of different things is looked through.
 */
export function useItemTable(options: ItemTableOptions) {
  const { t } = useI18n()

  const fieldDefs = ref<InventoryFieldDefinition[]>([])
  const tagNamesByItem = ref<Map<number, string[]>>(new Map())

  /**
   * The words the things here wear, read again whenever the list of things is.
   *
   * <p>Read once at mount it went stale the moment somebody tagged something: the tag was in the
   * dialogue that wrote it and nowhere on the page behind it, and the column stayed away until the
   * screen was left and come back to.
   */
  async function loadTags() {
    try {
      const worn = await inventoryItemTags(options.inventoryId())
      tagNamesByItem.value = new Map(worn.map(entry => [entry.itemId, entry.tags.map(tag => tag.name)]))
    } catch {
      tagNamesByItem.value = new Map()
    }
  }

  /**
   * The field definitions of the inventory, read once it is known.
   *
   * <p>A page loads the inventory after the list is mounted, so a read at mount asked for no inventory
   * at all and the field columns never appeared. The read follows the inventory instead, and of several
   * reads only the latest is kept.
   */
  let latestFieldRead = 0

  async function loadFields(inventoryId: number) {
    const run = ++latestFieldRead
    if (!inventoryId) {
      fieldDefs.value = []
      return
    }
    const fields = await listFields(inventoryId).catch(() => [])
    if (run === latestFieldRead) fieldDefs.value = fields
  }

  watch(() => options.inventoryId(), loadFields, {immediate: true})
  onMounted(loadTags)

  watch(() => options.items(), loadTags)

  /** Whether anything here wears a tag at all, which is what makes the column worth a column. */
  const anyTags = computed(() => [...tagNamesByItem.value.values()].some(names => names.length > 0))

  const metadataById = computed(() => {
    const map = new Map<number, InventoryItemMetadata>()
    for (const item of options.items()) map.set(item.id, parseItemMetadata(item.metadata))
    return map
  })

  function itemTagNames(item: InventoryItem): string[] {
    return tagNamesByItem.value.get(item.id) ?? []
  }

  /** What the field holds for the piece, empty where the field does not describe it. */
  function rawFieldValue(item: InventoryItem, def: InventoryFieldDefinition): CellValue {
    if (!describesPiece(def, item, fieldDefs.value)) return null
    return toCellValue(metadataById.value.get(item.id)?.fields[def.key]?.value)
  }

  /** The names of the kinds a kind's field can belong to, read off the pieces listed. */
  const kindNames = computed(() => {
    const kinds = new Map<number, string>()
    for (const item of options.items()) {
      const artId = item.artId
      const kind = options.artName?.(item)
      if (artId != null && kind) kinds.set(artId, kind)
    }
    return kinds
  })

  /** The column heading: a kind's field names the kind it belongs to. */
  function fieldLabel(def: InventoryFieldDefinition): string {
    const kind = def.artId != null ? kindNames.value.get(def.artId) : undefined
    return kind ? `${def.label} (${kind})` : def.label
  }

  /**
   * The fields that are columns: the inventory's and the kinds'. A field of one single piece shows on
   * that piece's page rather than as a column filled for one row.
   */
  const columnFields = computed(() => fieldDefs.value.filter(def => def.itemId == null))

  function fieldColumn(def: InventoryFieldDefinition): TableColumn<InventoryItem> {
    const base = {
      key: fieldColumnKey(def),
      label: fieldLabel(def),
      value: (item: InventoryItem) => rawFieldValue(item, def),
      defaultVisible: false,
    }
    const config = def.config
    switch (config.kind) {
      case 'DATE': return {...base, type: ColumnTypes.DATE}
      case 'CHOICE': return {...base, type: ColumnTypes.ENUM, options: config.options}
      case 'BOOLEAN': return {...base, type: ColumnTypes.BOOLEAN, booleanLabels: fieldBooleanLabels(config, t)}
      case 'NUMBER': return {
        ...base,
        type: ColumnTypes.NUMBER,
        display: item => {
          const value = rawFieldValue(item, def)
          if (value === null || value === undefined || value === '') return ''
          return config.unit ? `${value} ${config.unit}` : String(value)
        },
      }
      default: return {...base, type: ColumnTypes.TEXT}
    }
  }

  function holdingOf(item: InventoryItem): string[] {
    return [
      item.assignedTo ? HOLDING.ASSIGNED : HOLDING.NOT_ASSIGNED,
      item.containerId ? HOLDING.STORED : HOLDING.NOT_STORED,
    ]
  }

  const sizeOptions = computed(() => options.sizes().map(size => ({value: String(size.id), label: size.label ?? ''})))

  const ownerOptions = computed(() => itemOwnerOptions(t))

  const holdingOptions = computed(() => [
    {value: HOLDING.ASSIGNED, label: t('inventory.edit.filterAssigned')},
    {value: HOLDING.NOT_ASSIGNED, label: t('inventory.edit.filterNotAssigned')},
    {value: HOLDING.STORED, label: t('inventory.edit.filterInStorage')},
    {value: HOLDING.NOT_STORED, label: t('inventory.edit.filterNotInStorage')},
  ])

  const hasDuplicateId = (item: InventoryItem) => options.hasDuplicateId?.(item) ?? false

  /**
   * Whether any piece carries a taken id. Only then does the list show a column for it, which is what
   * its filter narrows the list to those pieces with.
   */
  const anyDuplicateId = computed(() => options.items().some(hasDuplicateId))

  const columns = computed<TableColumn<InventoryItem>[]>(() => [
    {key: 'name', label: t('inventory.edit.colName'), type: ColumnTypes.TEXT, value: item => item.name, pinned: true},
    {key: 'internalId', label: t('inventory.edit.colId'), type: ColumnTypes.TEXT, value: item => item.internalId, pinned: true},
    ...(options.hasSizes() ? [{
      key: 'size', label: t('inventory.edit.colSize'), type: ColumnTypes.ENUM,
      value: (item: InventoryItem) => item.sizeId == null ? null : String(item.sizeId), options: sizeOptions.value,
    }] : []),
    ...(options.isMixed() ? [{
      key: 'owner', label: t('inventory.edit.colOwner'), type: ColumnTypes.ENUM,
      value: (item: InventoryItem) => item.ownerKind, options: ownerOptions.value,
    }] : []),
    ...(anyTags.value ? [{
      key: 'tags', label: t('inventory.tag.column'), type: ColumnTypes.TEXT, value: itemTagNames,
    }] : []),
    {
      key: 'assigned', label: t('inventory.edit.colAssigned'), type: ColumnTypes.ENUM,
      value: holdingOf, options: holdingOptions.value,
      display: options.assignedName,
      sortValue: item => options.assignedName(item) || null,
    },
    ...(anyDuplicateId.value ? [{
      key: 'duplicateId', label: t('inventory.ids.column'), type: ColumnTypes.BOOLEAN,
      value: (item: InventoryItem) => hasDuplicateId(item),
      booleanLabels: {yes: t('inventory.ids.duplicate'), no: t('inventory.ids.unique')},
    }] : []),
    ...columnFields.value.map(fieldColumn),
  ])

  const table = useDataTable<InventoryItem>({
    id: () => `inventory-items:${options.inventoryId()}`,
    rows: options.items,
    columns,
    rowKey: item => item.id,
    searchText: item => [
      options.sizeLabel(item),
      options.assignedName(item),
      options.artName?.(item) ?? '',
      ...itemTagNames(item),
    ].join(' '),
    sort: {key: 'name'},
  })


  return {table, itemTagNames, hasDuplicateId}
}

export type ItemTableApi = ReturnType<typeof useItemTable>
