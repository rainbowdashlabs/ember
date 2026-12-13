/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import AppIcon from '@/components/display/AppIcon.vue'
import BaseBadge from '@/components/badge/BaseBadge.vue'
import BareButton from '@/components/button/BareButton.vue'
import Popover from '@/components/feedback/Popover.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {LendingAudience, LendingTerms, OfferShare} from '@/api/generated/schema'
import type {ShareTarget} from '@/api/lending'
import {priceText} from '@/components/lending/linePrice'
import ShareControl from './ShareControl.vue'
import TermsEditor from './TermsEditor.vue'
import {choiceOf, hasTerms, type ShareChoice} from './offerRows'

/**
 * How one row is offered at one level, as a chip: green with a tick where it is on offer, grey with a cross where it is
 * not, amber where it follows the row above, muted where it is held back. For the members and the public the price
 * stands under it, muted where it comes from the row above. A click opens the level's choices and, for the members and
 * the public, its terms; where the row is only shown the chip opens nothing.
 */
const props = withDefaults(defineProps<{
  audience: LendingAudience
  target: ShareTarget
  targetId: number
  targetName: string
  share: OfferShare | null
  /** Whether a piece follows its kind rather than the product where it has no rule of its own. */
  underKind?: boolean
  terms?: LendingTerms
  /** The terms of the row above that the row lends on while it has none of its own. */
  inherited?: LendingTerms
  readonly?: boolean
}>(), {underKind: false, terms: undefined, inherited: undefined, readonly: false})

const emit = defineEmits<{
  changed: []
}>()

const {t} = useI18n()

const choice = computed(() => choiceOf(props.share, props.target))

const LOOKS: Record<ShareChoice, {icon: string; tone: string}> = {
  all: {icon: 'check', tone: 'border-success/50 bg-success/15 text-success'},
  some: {icon: 'check', tone: 'border-success/50 bg-success/15 text-success'},
  none: {icon: 'xmark', tone: 'border-(--border) bg-(--bg) text-(--text-muted)'},
  inherit: {icon: 'equals', tone: 'border-info/60 bg-info/15 text-(--text)'},
  withheld: {icon: 'ban', tone: 'border-(--border) bg-(--bg) text-(--text-muted) opacity-70'},
}
const look = computed(() => LOOKS[choice.value])

const state = computed(() => {
  if (choice.value === 'some' && props.share?.scope === 'SPECIFIC') {
    return t('lendingOffer.choice.someCount', {count: props.share.partnerIds.length})
  }
  return t(`lendingOffer.markState.${choice.value}`)
})
const label = computed(() => t('lendingOffer.levelMark', {level: t(`lendingOffer.audienceShort.${props.audience}`), state: state.value}))

const price = computed(() => {
  if (!hasTerms(props.audience)) return null
  const unit = (key: string) => t(`lendingOffer.unit.${key}`)
  const own = priceText(props.terms?.price, unit)
  if (own) return {text: own, inherited: false}
  const above = priceText(props.inherited?.price, unit)
  return above ? {text: above, inherited: true} : null
})
</script>

<template>
  <div class="flex flex-col items-start gap-0.5" :data-testid="`lending-offer-chip-${audience}`">
    <BaseBadge v-if="readonly" :bg-class="`gap-1 border ${look.tone}`" :title="t(`lendingOffer.audienceHint.${audience}`)">
      <AppIcon :icon="['fas', look.icon]" class="h-3 w-3"/>{{ label }}
    </BaseBadge>
    <Popover v-else :label="t(`lendingOffer.audience.${audience}`)" role="dialog" panel-class="w-80 max-w-[calc(100vw-8px)] p-3 space-y-3"
             :test-id="`lending-offer-level-${audience}`">
      <template #trigger="{toggle, triggerAttrs}">
        <BareButton class="inline-flex items-center gap-1 rounded-full border px-2 py-0.5 text-xs font-medium whitespace-nowrap"
                :class="look.tone" :title="t(`lendingOffer.audienceHint.${audience}`)"
                :aria-label="t('lendingOffer.levelEditFor', {level: t(`lendingOffer.audience.${audience}`), name: targetName})"
                :data-testid="`lending-offer-level-${audience}-trigger`" :data-choice="choice" v-bind="triggerAttrs" @click="toggle">
          <AppIcon :icon="['fas', look.icon]" class="h-3 w-3"/>{{ label }}
        </BareButton>
      </template>
      <SubHeader>{{ t(`lendingOffer.audience.${audience}`) }}</SubHeader>
      <MutedText tag="p" size="sm">{{ t(`lendingOffer.audienceHint.${audience}`) }}</MutedText>
      <ShareControl :target="target" :target-id="targetId" :target-name="targetName" :share="share" :under-kind="underKind"
                    :audience="audience" listed @changed="emit('changed')"/>
      <TermsEditor v-if="hasTerms(audience)" :target="target" :target-id="targetId" :target-name="targetName" :audience="audience"
                   :terms="terms" :inherited="inherited" @changed="emit('changed')"/>
    </Popover>
    <MutedText v-if="price" size="sm" :class="{italic: price.inherited}" :data-testid="`lending-offer-price-${audience}`">
      {{ price.text }}
    </MutedText>
  </div>
</template>
