/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import DividedList from '@/components/container/DividedList.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {CartLineView} from '@/api/generated/schema'
import CartLineRow from '../lendingcartview/CartLineRow.vue'

/** What a loan a manager puts together lends so far, each line changed or taken out where it stands. */
defineProps<{
  lines: CartLineView[]
}>()

const emit = defineEmits<{
  quantity: [lineId: number, quantity: number]
  remove: [lineId: number]
}>()

const {t} = useI18n()
</script>

<template>
  <section class="space-y-2">
    <SubHeader>{{ t('lendToMember.lines') }}</SubHeader>
    <MutedText v-if="lines.length === 0" tag="p">{{ t('lendToMember.noLines') }}</MutedText>
    <DividedList v-else data-testid="loan-draft-lines">
      <CartLineRow v-for="line in lines" :key="line.id" :line="line"
                   @quantity="emit('quantity', line.id, $event)" @remove="emit('remove', line.id)"/>
    </DividedList>
  </section>
</template>
