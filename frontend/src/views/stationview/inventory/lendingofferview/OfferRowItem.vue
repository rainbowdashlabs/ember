/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import AppIcon from '@/components/display/AppIcon.vue'
import BareButton from '@/components/button/BareButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import PieceThumb from '@/components/inventory/PieceThumb.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {LendingAudience} from '@/api/generated/schema'
import {pictureUrl} from '@/api/inventoryPictures'
import {glyphFor} from '@/util/glyph'
import LevelChip from './LevelChip.vue'
import {inheritedTerms, LENDING_AUDIENCES, noLevels, shareAt, type OfferLevels, type OfferRow} from './offerRows'

/**
 * One row of the offer page: selected for bulk changes, its photo, name and what it counts, its text, and a chip per
 * level that shows and sets how it is offered to the partners, the members and the public, the latter two with their
 * price. A row the borrower looked through does not see is greyed out. A kind with pieces of its own folds them away
 * behind a toggle.
 */
const props = withDefaults(defineProps<{
  row: OfferRow
  /** How many pieces the row stands for, shown beside its name. */
  count?: number
  editable: boolean
  /** Whether the row is only shown, as in the help centre. */
  readonly?: boolean
  /** Whether the pieces below the row are shown, or {@code undefined} where it has none to fold. */
  expanded?: boolean
  /** How the station offers its rows at every level. */
  levels?: OfferLevels
  /** The level the page is looked at through, whose borrower the greyed rows are hidden from. */
  viewedAt?: LendingAudience
}>(), {count: undefined, readonly: false, expanded: undefined, levels: noLevels, viewedAt: LendingAudience.PARTNERS})

const selected = defineModel<boolean>('selected', {required: true})

const emit = defineEmits<{
  edit: []
  changed: []
  expand: []
}>()

const {t} = useI18n()
const look = computed(() => ({
  pictureSrc: props.row.pictureKey ? pictureUrl(props.row.pictureKey, 128) : null,
  glyph: glyphFor({icon: null, color: null, homogeneous: props.row.target !== 'item'}),
}))
const hidden = computed(() => props.row.visible === false)
const nested = computed(() => props.row.depth > 0)
const INDENT = ['', 'pl-6', 'pl-12'] as const

const chips = computed(() => LENDING_AUDIENCES.map(audience => {
  const terms = props.levels.terms.get(audience) ?? new Map()
  return {
    audience,
    share: shareAt(props.row, audience, props.levels),
    terms: terms.get(props.row.key),
    inherited: inheritedTerms(props.row, terms),
  }
}))
</script>

<template>
  <li class="flex flex-wrap items-center gap-3 py-2" :class="[INDENT[row.depth] ?? 'pl-12', hidden ? 'opacity-50' : '']"
      :data-hidden="hidden || undefined" data-testid="lending-offer-row">
    <BareButton v-if="expanded != null" class="w-4 shrink-0 text-(--text-muted) hover:text-primary"
                :aria-label="t(expanded ? 'lendingOffer.collapsePieces' : 'lendingOffer.expandPieces', {name: row.name})"
                :aria-expanded="expanded" data-testid="lending-offer-expand" @click="emit('expand')">
      <AppIcon :icon="['fas', expanded ? 'chevron-down' : 'chevron-right']" class="h-3 w-3"/>
    </BareButton>
    <CheckboxInput v-if="!readonly" v-model="selected" :aria-label="t('lendingOffer.select', {name: row.name})"/>
    <PieceThumb v-bind="look"/>
    <div class="min-w-0 flex-1">
      <p :class="nested ? '' : 'font-medium'">{{ row.name }} <MutedText v-if="row.detail">({{ row.detail }})</MutedText></p>
      <MutedText v-if="count != null" tag="p">{{ count === 1 ? t('lendingOffer.pieceOne') : t('lendingOffer.pieces', {count}) }}</MutedText>
      <div class="flex flex-wrap gap-1">
        <InfoBadge v-if="!nested && !row.description.trim()">{{ t('lendingOffer.noDescription') }}</InfoBadge>
        <InfoBadge v-if="!nested && !row.pictureKey">{{ t('lendingOffer.noPicture') }}</InfoBadge>
        <MutedText v-if="hidden">{{ t(`lendingOffer.hiddenFor.${viewedAt}`) }}</MutedText>
      </div>
    </div>
    <div class="flex basis-full flex-wrap items-start gap-2 sm:basis-auto" data-testid="lending-offer-chips">
      <LevelChip v-for="chip in chips" :key="chip.audience" :audience="chip.audience" :target="row.target" :target-id="row.id"
                 :target-name="row.name" :share="chip.share" :under-kind="row.target === 'item' && row.artId != null"
                 :terms="chip.terms" :inherited="chip.inherited" :readonly="readonly" @changed="emit('changed')"/>
    </div>
    <SecondaryButton v-if="editable && !readonly" :icon="['fas', 'pen']" :aria-label="t('lendingOffer.editFor', {name: row.name})" @click="emit('edit')">
      {{ t('lendingOffer.edit') }}
    </SecondaryButton>
  </li>
</template>
