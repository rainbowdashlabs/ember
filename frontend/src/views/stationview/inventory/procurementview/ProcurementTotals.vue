/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import BareButton from '@/components/button/BareButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import LinkButton from '@/components/button/LinkButton.vue'
import type {ProcurementTotal} from './orderTotals'

/**
 * How much is still to be procured, one line per inventory and size with planned and ordered apart.
 * Choosing a line shows only its orders below; choosing it again, or "show all", shows every order.
 */
defineProps<{
  totals: ProcurementTotal[]
}>()

const selected = defineModel<string | null>({required: true})

const {t} = useI18n()

function what(total: ProcurementTotal): string {
  return total.sizeLabel ? `${total.inventoryName} · ${total.sizeLabel}` : total.inventoryName
}

function toggle(key: string) {
  selected.value = selected.value === key ? null : key
}
</script>

<template>
  <section v-if="totals.length > 0" class="space-y-2" data-testid="procurement-totals">
    <div class="flex items-center justify-between gap-2">
      <SubHeader>{{ t('procurement.totalsTitle') }}</SubHeader>
      <LinkButton v-if="selected" data-testid="procurement-totals-all" @click="selected = null">
        {{ t('procurement.totalsShowAll') }}
      </LinkButton>
    </div>
    <ul class="divide-y divide-(--border) rounded-theme border border-(--border)">
      <li v-for="total in totals" :key="total.key">
        <BareButton :aria-pressed="selected === total.key" :aria-label="t('procurement.totalsFilter', {what: what(total)})"
                    class="flex w-full items-center justify-between gap-2 px-3 py-2 text-left text-sm"
                    :class="selected === total.key ? 'bg-primary/10' : ''"
                    data-testid="procurement-total" @click="toggle(total.key)">
          <span class="font-medium">{{ what(total) }}</span>
          <span class="text-(--text-muted)">{{ t('procurement.totalsLine', {planned: total.planned, ordered: total.ordered}) }}</span>
        </BareButton>
      </li>
    </ul>
  </section>
</template>
