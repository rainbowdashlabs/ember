/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts" generic="Item">
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppLink from '@/components/navigation/AppLink.vue'

/**
 * One finance section of an overview: a title, a line with the totals, the first few items each as a link with a
 * subline and a trailing part, and an optional link to the whole list. The overview page and the dashboard panel
 * build their sections on it, so each section only names what goes into the slots.
 *
 * Slots: `title` for the text of an item's link, `subline` below it, `trailing` at the end of the row (a badge, an
 * amount), each given the item.
 */
defineProps<{
  title: string
  /** The totals of the whole list, shown above the items. */
  summary: string
  items: Item[]
  /** A key unique within the items. */
  itemKey: (item: Item) => string | number
  /** Where an item's link leads. */
  href: (item: Item) => string
  /** The test id of the section; the totals line takes `<testId>-sums` and the link to the whole list `<testId>-all`. */
  testId: string
  /** The test id of an item's row. */
  rowTestId: (item: Item) => string
  /** Where the whole list is; no link to it without one. */
  allHref?: string
  allLabel?: string
}>()

defineSlots<{
  title(props: {item: Item}): unknown
  subline(props: {item: Item}): unknown
  trailing(props: {item: Item}): unknown
}>()
</script>

<template>
  <section class="space-y-2" :data-testid="testId">
    <SubHeader>{{ title }}</SubHeader>
    <NeutralContainer class="space-y-3">
      <MutedText tag="p" size="sm" :data-testid="`${testId}-sums`">{{ summary }}</MutedText>
      <ul class="divide-y divide-(--border)">
        <li v-for="item in items" :key="itemKey(item)" class="flex flex-wrap items-center justify-between gap-2 py-2"
            :data-testid="rowTestId(item)">
          <div class="min-w-0">
            <AppLink :href="href(item)" class="font-medium">
              <slot name="title" :item="item"/>
            </AppLink>
            <MutedText tag="p" size="sm">
              <slot name="subline" :item="item"/>
            </MutedText>
          </div>
          <div class="flex items-center gap-2">
            <slot name="trailing" :item="item"/>
          </div>
        </li>
      </ul>
      <AppLink v-if="allHref && allLabel" :href="allHref" :data-testid="`${testId}-all`">{{ allLabel }}</AppLink>
    </NeutralContainer>
  </section>
</template>
