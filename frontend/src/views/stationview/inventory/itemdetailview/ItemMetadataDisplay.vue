/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useInventoryRoutes} from '@/composables/useInventoryRoutes'
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import MemberName from '@/components/avatar/MemberName.vue'
import ItemFact from './ItemFact.vue'
import {
  ItemOwner,
  type InventoryItem,
  type InventorySize,
  type ItemLocationResponse,
} from '@/api/generated/schema'
import type {PersonIdentity} from '@/util/personIdentity'
import {formatDate} from '@/util/format'
import {useLastBox} from '@/composables/useLastBox'

const routes = useInventoryRoutes()

const props = withDefaults(
    defineProps<{
      item: InventoryItem
      sizes: InventorySize[]
      location: ItemLocationResponse | null
      assignedMemberIdentity: PersonIdentity | null
      /** What kind of thing this piece is, or null when nobody has said, which is the ordinary state. */
      artName?: string | null
      /** The tags the piece carries, empty for most pieces. */
      tagNames?: string[]
    }>(),
    {artName: null, tagNames: () => []},
)

const {t} = useI18n()

function sizeLabel(sizeId?: number | null): string {
  if (sizeId == null) return '-'
  return props.sizes.find(s => s.id === sizeId)?.label ?? String(sizeId)
}

/** Who has the item right now, which is a different question from who owns it. */
const custodyLabel = computed(() =>
    props.item.custody ? t(`itemDetail.custodyValues.${props.item.custody}`) : '-')

/**
 * Names the owner. A Träger reads the same whether or not it uses Ember, because distinguishing the two
 * shows nothing the reader can act on.
 */
const ownerLabel = computed(() =>
  props.item.ownerKind === ItemOwner.CLUSTER ? t('itemDetail.ownerCluster') : t('itemDetail.ownerStation'))

/**
 * The box the piece lay in before it was handed out, shown while it has no place of its own: in a
 * member's hands, or back without a place, for example after a swap.
 */
const {path: lastBoxPath} = useLastBox(() => props.item.containerId == null ? props.item.lastContainerId : null)
</script>

<template>
  <div class="grid grid-cols-2 sm:grid-cols-4 gap-4 text-sm">
    <ItemFact v-if="props.item.internalId" :label="t('itemDetail.internalId')">
      <span class="font-mono">{{ props.item.internalId }}</span>
    </ItemFact>
    <ItemFact v-if="props.artName" :label="t('inventory.art.field')">
      <span>{{ props.artName }}</span>
    </ItemFact>
    <ItemFact v-if="props.tagNames.length > 0" :label="t('inventory.tag.field')">
      <span class="flex flex-wrap gap-1">
        <SecondaryBadge v-for="name in props.tagNames" :key="name">{{ name }}</SecondaryBadge>
      </span>
    </ItemFact>
    <ItemFact v-if="props.sizes.length > 0" :label="t('itemDetail.size')">
      <span>{{ sizeLabel(props.item.sizeId) }}</span>
    </ItemFact>
    <ItemFact :label="t('itemDetail.owner')">
      <span>{{ ownerLabel }}</span>
    </ItemFact>
    <ItemFact :label="t('itemDetail.custody')">
      <span>{{ custodyLabel }}</span>
    </ItemFact>
    <ItemFact :label="t('itemDetail.status')">
      <ErrorBadge v-if="props.item.lostAt">{{ t('profile.lostSince') }} {{ formatDate(props.item.lostAt) }}</ErrorBadge>
      <SuccessBadge v-else-if="props.item.assignedTo">{{ t('itemDetail.statusAssigned') }}</SuccessBadge>
      <InfoBadge v-else>{{ t('itemDetail.available') }}</InfoBadge>
    </ItemFact>
    <ItemFact v-if="props.assignedMemberIdentity" :label="t('itemDetail.assignedTo')">
      <MemberName :identity="props.assignedMemberIdentity"/>
    </ItemFact>
    <div v-if="props.location && props.location.pathSegments.length > 0" class="col-span-2 sm:col-span-4">
      <FieldLabel class="text-xs">{{ t('itemDetail.location') }}</FieldLabel>
      <span class="text-sm">
        <template v-for="(seg, i) in props.location.pathSegments" :key="i">
          <router-link
              :to="{name: routes.container, params: {id: String(props.location.pathIds[i])}}"
              class="hover:underline"
          >
            {{ seg }}
          </router-link>
          <span v-if="i < props.location.pathSegments.length - 1" class="text-(--text-muted)"> / </span>
        </template>
      </span>
    </div>
    <div v-if="lastBoxPath" class="col-span-2 sm:col-span-4 text-sm" data-testid="item-last-box">
      <router-link
          :to="{name: routes.container, params: {id: String(props.item.lastContainerId)}}"
          class="hover:underline"
      >
        {{ t('inventory.lastBox.lastIn', {path: lastBoxPath}) }}
      </router-link>
    </div>
  </div>
</template>
