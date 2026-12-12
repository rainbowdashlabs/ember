/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import DividedList from '@/components/container/DividedList.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import LinePriceTag from '@/components/lending/LinePriceTag.vue'
import type {OwnLoanLine} from '@/api/generated/schema'

/**
 * What a member's loan lends, each line with how many, the prices copied onto it when the loan was made and the
 * combination of them its days are priced at.
 */
defineProps<{
  lines: OwnLoanLine[]
}>()

const {t} = useI18n()
</script>

<template>
  <section class="space-y-2">
    <SubHeader>{{ t('lendingOwn.lines') }}</SubHeader>
    <DividedList data-testid="own-loan-lines">
      <li v-for="(line, index) in lines" :key="index" class="flex flex-wrap items-center justify-between gap-2 p-3">
        <span>{{ line.quantity }}× {{ line.label }}</span>
        <LinePriceTag :price="line.price" :cover="line.cover"/>
      </li>
    </DividedList>
  </section>
</template>
