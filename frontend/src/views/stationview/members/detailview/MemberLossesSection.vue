/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SizeBadge from '@/components/badge/SizeBadge.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {inventory} from '@/api'
import type {ItemLoss} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {formatDate} from '@/util/format'
import {pieceLabel} from '@/util/pieceLabel'

/**
 * What a member has lost or damaged and got replaced, the latest first, from the loss book. Shown only
 * once there is something in it.
 */
const props = defineProps<{
  memberId: number
}>()

const {t} = useI18n()
const losses = ref<ItemLoss[]>([])

const {failure} = useAsyncLoader(async (isCurrent) => {
  const answer = await inventory.memberLosses(props.memberId)
  if (isCurrent()) losses.value = answer
})

function howLost(loss: ItemLoss): string {
  return loss.lostAt
    ? t('memberDetail.lossLost', {day: formatDate(loss.lostAt)})
    : t('memberDetail.lossDamaged', {day: loss.damagedAt ? formatDate(loss.damagedAt) : ''})
}

function label(loss: ItemLoss): string {
  return pieceLabel({name: loss.itemName, internalId: loss.internalId})
}
</script>

<template>
  <FailureAlert :failure="failure"/>
  <section v-if="losses.length > 0" class="space-y-2" data-testid="member-losses">
    <SubHeader>{{ t('memberDetail.lossesTitle', {count: losses.length}) }}</SubHeader>
    <ul class="divide-y divide-(--border)">
      <li v-for="loss in losses" :key="loss.id" class="py-2" data-testid="member-loss">
        <div class="flex flex-wrap items-center gap-2">
          <span class="font-medium">{{ label(loss) }}</span>
          <SizeBadge v-if="loss.sizeLabel">{{ loss.sizeLabel }}</SizeBadge>
          <MutedText>{{ loss.inventoryName }}</MutedText>
        </div>
        <MutedText tag="p">
          {{ howLost(loss) }} · {{ t('memberDetail.lossReplaced', {day: formatDate(loss.replacedAt)}) }}
        </MutedText>
        <MutedText v-if="loss.note" tag="p" class="whitespace-pre-line">{{ loss.note }}</MutedText>
      </li>
    </ul>
  </section>
</template>
