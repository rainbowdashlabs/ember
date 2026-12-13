/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import AppLink from '@/components/navigation/AppLink.vue'
import type {InventorySet, OfferProduct} from '@/api/generated/schema'
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {useRouter} from 'vue-router'
import OfferRowItem from './OfferRowItem.vue'
import SetList from '@/components/inventory/SetList.vue'
import {LendingAudience} from '@/api/generated/schema'
import {noLevels, rowsOf, type OfferLevels, type OfferRow} from './offerRows'

/**
 * One product of the offer page: its row, a row per kind, and in an inventory of different things a row
 * per piece. In an inventory of copies single pieces keep their rules on the inventory's page. The pieces of
 * a kind start folded, so a long kind does not stretch the card.
 */
const props = withDefaults(defineProps<{
  product: OfferProduct
  selected: ReadonlySet<string>
  editable: boolean
  /** Whether the card is only shown, as in the help centre. */
  readonly?: boolean
  /** How the station offers its rows at every level. */
  levels?: OfferLevels
  /** The level the page is looked at through. */
  viewedAt?: LendingAudience
}>(), {readonly: false, levels: noLevels, viewedAt: LendingAudience.PARTNERS})

const emit = defineEmits<{
  toggle: [key: string, selected: boolean]
  edit: [row: OfferRow]
  changed: []
}>()

const {t} = useI18n()
const routes = useInventoryRoutes()
const router = useRouter()
const rows = computed(() => rowsOf(props.product))
const opened = ref<ReadonlySet<string>>(new Set())
const foldable = computed(() => new Set(rows.value
  .filter(row => row.target === 'item' && row.depth === 2)
  .map(row => `art:${row.artId}`)))
const shownRows = computed(() => rows.value.filter(row =>
  row.target !== 'item' || row.depth < 2 || opened.value.has(`art:${row.artId}`)))

function expandedOf(row: OfferRow): boolean | undefined {
  return foldable.value.has(row.key) ? opened.value.has(row.key) : undefined
}

function toggleOpen(key: string) {
  const next = new Set(opened.value)
  if (!next.delete(key)) next.add(key)
  opened.value = next
}
const counts = computed(() => new Map<string, number>([
  [`inventory:${props.product.inventoryId}`, props.product.pieceCount],
  ...props.product.kinds.map(kind => [`art:${kind.artId}`, kind.pieceCount] as [string, number]),
]))
const sets = computed<InventorySet[]>(() => props.product.sets.map(set => ({
  id: set.setId, inventoryId: props.product.inventoryId, name: set.name, description: set.description,
  pictureKey: set.pictureKey, position: set.position, parts: set.parts,
})))
const setKinds = computed(() => props.product.kinds.map(kind => ({id: kind.artId, name: kind.name})))
const loosePieces = computed(() => props.product.pieces
  .filter(piece => piece.artId == null)
  .map(piece => ({id: piece.itemId, name: piece.name})))

function setMark(set: InventorySet): string {
  const offer = props.product.sets.find(candidate => candidate.setId === set.id)
  const whole = offer?.visible ?? offer?.offered ?? false
  return whole ? t('lendingOffer.setOffered') : t('lendingOffer.setNotOffered')
}

const inventoryHref = computed(() => routes.detail
    ? router.resolve({name: routes.detail, params: {id: props.product.inventoryId}}).href
    : '')
</script>

<template>
  <section class="rounded-theme border border-(--border) px-3" data-testid="lending-offer-card">
    <ul class="divide-y divide-(--border)">
      <OfferRowItem v-for="row in shownRows" :key="row.key" :row="row" :count="counts.get(row.key)" :expanded="expandedOf(row)"
                      :editable="editable" :readonly="readonly" :levels="levels" :viewed-at="viewedAt" :selected="selected.has(row.key)" @update:selected="value => emit('toggle', row.key, value)"
                      @edit="emit('edit', row)" @changed="emit('changed')" @expand="toggleOpen(row.key)"/>
    </ul>
    <div v-if="!product.homogeneous && (product.sets.length > 0 || (editable && !readonly))" class="border-t border-(--border) py-3">
      <SetList :inventory-id="product.inventoryId" :sets="sets" :kinds="setKinds" :pieces="loosePieces"
               :editable="editable && !readonly" :mark-of="setMark" @changed="emit('changed')"/>
    </div>
    <p v-if="product.homogeneous && inventoryHref" class="py-2 text-xs">
      <AppLink :href="inventoryHref">{{ t('lendingOffer.singlePieces') }}</AppLink>
    </p>
  </section>
</template>
