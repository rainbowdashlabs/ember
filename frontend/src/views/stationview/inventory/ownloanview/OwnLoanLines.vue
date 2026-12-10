/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import DividedList from '@/components/container/DividedList.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {OwnLoanLine} from '@/api/generated/schema'
import {formatCents} from '@/util/price'

/** What a member's loan lends, each line with how many and the price copied onto it when the loan was made. */
defineProps<{
  lines: OwnLoanLine[]
}>()

const {t} = useI18n()

function priceOf(line: OwnLoanLine): string {
  if (line.priceCents == null || !line.priceUnit) return ''
  return `${formatCents(line.priceCents)} ${t(`lendingOffer.unit.${line.priceUnit}`)}`
}
</script>

<template>
  <section class="space-y-2">
    <SubHeader>{{ t('lendingOwn.lines') }}</SubHeader>
    <DividedList data-testid="own-loan-lines">
      <li v-for="(line, index) in lines" :key="index" class="flex flex-wrap items-center justify-between gap-2 p-3">
        <span>{{ line.quantity }}× {{ line.label }}</span>
        <span class="text-sm">
          <span v-if="priceOf(line)" class="font-medium">{{ priceOf(line) }}</span>
          <MutedText v-if="line.priceNote"> · {{ line.priceNote }}</MutedText>
        </span>
      </li>
    </DividedList>
  </section>
</template>
