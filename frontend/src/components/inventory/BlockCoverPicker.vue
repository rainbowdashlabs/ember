/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import RadioInput from '@/components/input/toggle/RadioInput.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import QuantityStepper from '@/components/input/number/QuantityStepper.vue'
import type {BlockCover, BlockMode, CoverKind, CoverPiece} from './blockCover'
import {pieceLabel} from '@/util/pieceLabel'

/**
 * How much of one product or kind a block holds back: all of it, a number of its pieces without saying
 * which, or chosen pieces from a list with a search. On a product with kinds the first two can be narrowed
 * to one kind. A kind's own block offers only all or a number.
 */
const cover = defineModel<BlockCover>({required: true})

const props = withDefaults(defineProps<{
  /** The kinds of the product, to narrow all or a number to one of them. */
  kinds: CoverKind[]
  /** The pieces that can be chosen. */
  pieces: CoverPiece[]
  /** Whether the block is for one kind already, which leaves out the kind choice and chosen pieces. */
  kindFixed?: boolean
  /** Whether chosen pieces may be offered, which needs the pieces of the inventory to be readable. */
  piecesAllowed?: boolean
  /** Whether the pieces are still being read, which shows neither the list nor that there are none. */
  piecesLoading?: boolean
}>(), {kindFixed: false, piecesAllowed: true, piecesLoading: false})

const {t} = useI18n()
const kindId = useId()
const quantityId = useId()
const searchId = useId()
const search = ref('')

const modes = computed<BlockMode[]>(() => props.kindFixed || !props.piecesAllowed ? ['ALL', 'COUNT'] : ['ALL', 'COUNT', 'PIECES'])
const shownPieces = computed(() => {
  const needle = search.value.trim().toLowerCase()
  if (!needle) return props.pieces
  return props.pieces.filter(piece => `${piece.name} ${piece.internalId ?? ''}`.toLowerCase().includes(needle))
})

function setMode(mode: string | undefined) {
  if (mode) cover.value = {...cover.value, mode: mode as BlockMode}
}

function setKind(value: string | number | null | undefined) {
  cover.value = {...cover.value, artId: value === '' || value == null ? null : Number(value)}
}

function setQuantity(quantity: number) {
  cover.value = {...cover.value, quantity}
}

function togglePiece(itemId: number, chosen: boolean) {
  const itemIds = cover.value.itemIds.filter(id => id !== itemId)
  cover.value = {...cover.value, itemIds: chosen ? [...itemIds, itemId] : itemIds}
}
</script>

<template>
  <div class="space-y-3" data-testid="block-cover-picker">
    <fieldset class="space-y-1">
      <legend><FieldLabel>{{ t('lendingBlockCover.what') }}</FieldLabel></legend>
      <label v-for="mode in modes" :key="mode" class="flex cursor-pointer items-center gap-2 text-sm">
        <RadioInput :model-value="cover.mode" :value="mode" :data-testid="`block-cover-${mode}`" @update:model-value="setMode"/>
        <span>{{ t(`lendingBlockCover.mode.${mode}`) }}</span>
      </label>
    </fieldset>
    <div v-if="!kindFixed && kinds.length > 0 && cover.mode !== 'PIECES'" class="space-y-1">
      <FieldLabel :for="kindId">{{ t('lendingBlockCover.kind') }}</FieldLabel>
      <SelectInput :id="kindId" :model-value="cover.artId === null ? '' : String(cover.artId)" data-testid="block-cover-kind"
                   @update:model-value="setKind">
        <option value="">{{ t('lendingBlockCover.allKinds') }}</option>
        <option v-for="kind in kinds" :key="kind.id" :value="String(kind.id)">{{ kind.name }}</option>
      </SelectInput>
    </div>
    <div v-if="cover.mode === 'COUNT'" class="space-y-1">
      <FieldLabel :for="quantityId">{{ t('lendingBlockCover.quantity') }}</FieldLabel>
      <QuantityStepper :id="quantityId" :model-value="cover.quantity" :label="t('lendingBlockCover.quantity')"
                       @update:model-value="setQuantity"/>
    </div>
    <div v-if="cover.mode === 'PIECES'" class="space-y-2">
      <FieldLabel :for="searchId">{{ t('lendingBlockCover.search') }}</FieldLabel>
      <TextInput :id="searchId" v-model="search" :placeholder="t('lendingBlockCover.searchPlaceholder')"/>
      <template v-if="piecesLoading"/>
      <MutedText v-else-if="pieces.length === 0" tag="p" size="sm">{{ t('lendingBlockCover.noPieces') }}</MutedText>
      <ul v-else class="max-h-64 space-y-1 overflow-y-auto" data-testid="block-cover-pieces">
        <li v-for="piece in shownPieces" :key="piece.id">
          <label class="flex cursor-pointer items-center gap-2 text-sm">
            <CheckboxInput :model-value="cover.itemIds.includes(piece.id)" @update:model-value="value => togglePiece(piece.id, value)"/>
            <span>{{ pieceLabel(piece) }}</span>
          </label>
        </li>
      </ul>
    </div>
  </div>
</template>
