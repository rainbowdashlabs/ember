/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import SelectInput from '@/components/input/select/SelectInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import LinkButton from '@/components/button/LinkButton.vue'
import BareButton from '@/components/button/BareButton.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import MutedText from '@/components/typography/MutedText.vue'
import LendingShareModal from '@/components/lending/LendingShareModal.vue'
import * as lending from '@/api/lending'
import {LendingAudience, type OfferShare} from '@/api/generated/schema'
import type {ShareTarget} from '@/api/lending'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {choiceOf, choicesFor, type ShareChoice} from './offerRows'

/**
 * Who a product, a kind or a piece is offered to at one level, set with one choice: nobody (a product) or
 * as the product (a kind or piece), everybody at the level, chosen partners, or held back. Chosen partners
 * are picked in the share dialog, and only partner stations can be chosen one by one. Listed, as in a level's chip on
 * the offer page, every choice is an entry of its own with a tick at the one that holds, so one click sets it.
 */
const props = withDefaults(defineProps<{
  target: ShareTarget
  targetId: number
  targetName: string
  share: OfferShare | null
  /** Whether a piece follows its kind rather than the product where it has no rule of its own. */
  underKind?: boolean
  /** Whether the choice is only shown, as in the help centre. */
  readonly?: boolean
  /** The level the rule is set at. */
  audience?: LendingAudience
  /** Whether the choices stand as a list of entries rather than in a select. */
  listed?: boolean
}>(), {audience: LendingAudience.PARTNERS, listed: false})

const emit = defineEmits<{
  changed: []
}>()

const {t} = useI18n()
const id = useId()
const choice = computed(() => choiceOf(props.share, props.target))
const pickerOpen = ref(false)

const {run, running, failure} = useAsyncAction(async (next: ShareChoice) => {
  if (next === 'none' || next === 'inherit') await lending.removeShare(props.target, props.targetId, props.audience)
  else if (next === 'all') await lending.setShare(props.target, props.targetId, {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []}, props.audience)
  else if (next === 'withheld') await lending.setShare(props.target, props.targetId, {grant: 'WITHHOLD', scope: 'ALL_PARTNERS', partnerIds: []}, props.audience)
  emit('changed')
})

function pick(event: Event) {
  const select = event.target as HTMLSelectElement
  const next = select.value as ShareChoice
  select.value = choice.value
  choose(next)
}

function choose(next: ShareChoice) {
  if (next === 'some') {
    pickerOpen.value = true
    return
  }
  void run(next)
}

function label(option: ShareChoice): string {
  if (option === 'some' && props.share?.scope === 'SPECIFIC') {
    if (props.share.groups.length > 0) {
      return t('lendingOffer.choice.someCountGroups', {groups: props.share.groups.length, count: props.share.partnerIds.length})
    }
    return t('lendingOffer.choice.someCount', {count: props.share.partnerIds.length})
  }
  if (option === 'inherit' && props.underKind) return t('lendingOffer.choice.inheritKind')
  if (option === 'all' && props.audience !== LendingAudience.PARTNERS) return t(`lendingOffer.choiceAll.${props.audience}`)
  return t(`lendingOffer.choice.${option}`)
}
</script>

<template>
  <div class="min-w-40">
    <FieldLabel v-if="!readonly" :for="id" class="sr-only">{{ t('lendingOffer.shareFor', {name: targetName}) }}</FieldLabel>
    <MutedText v-if="readonly">{{ label(choice) }}</MutedText>
    <ul v-else-if="listed" class="space-y-0.5" data-testid="lending-offer-share-list">
      <li v-for="option in choicesFor(target, audience)" :key="option">
        <BareButton class="flex w-full items-center gap-2 rounded-theme px-2 py-1 text-left text-sm hover:bg-bg-light-accent dark:hover:bg-bg-dark-accent"
                    :class="{'font-medium': option === choice}" :disabled="running" :aria-pressed="option === choice"
                    :data-testid="`lending-offer-share-${option}`" @click="option !== choice && choose(option)">
          <AppIcon :icon="['fas', 'check']" class="h-3 w-3" :class="option === choice ? 'text-success' : 'invisible'"/>
          {{ label(option) }}
        </BareButton>
      </li>
    </ul>
    <template v-else>
      <SelectInput :id="id" :model-value="choice" class="w-full" :disabled="running" data-testid="lending-offer-share" @change="pick">
        <option v-for="option in choicesFor(target, audience)" :key="option" :value="option">{{ label(option) }}</option>
      </SelectInput>
      <LinkButton v-if="choice === 'some'" @click="pickerOpen = true">{{ t('lendingOffer.changePartners') }}</LinkButton>
    </template>
    <LinkButton v-if="listed && choice === 'some'" @click="pickerOpen = true">{{ t('lendingOffer.changePartners') }}</LinkButton>
    <FailureAlert :failure="failure"/>
    <LendingShareModal v-if="audience === LendingAudience.PARTNERS" v-model="pickerOpen" :target="target" :target-id="targetId" :target-name="targetName" @saved="emit('changed')"/>
  </div>
</template>
