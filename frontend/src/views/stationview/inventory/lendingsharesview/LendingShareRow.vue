/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import StationBadge from '@/components/badge/StationBadge.vue'
import EditButton from '@/components/button/EditButton.vue'
import PieceThumb from '@/components/inventory/PieceThumb.vue'
import {LendingAudience, type ShareDetail} from '@/api/generated/schema'
import {pictureUrl} from '@/api/inventoryPictures'
import {glyphFor} from '@/util/glyph'

const props = withDefaults(defineProps<{
  detail: ShareDetail
  label: string
  /** The level the rule belongs to, which decides how a rule for everybody reads. */
  audience?: LendingAudience
}>(), {audience: LendingAudience.PARTNERS})

defineEmits<{ edit: [] }>()

const {t} = useI18n()

/** What the shared thing is shown with: its kind's photo or icon, otherwise its inventory's. */
const pictureSrc = computed(() => props.detail.pictureKey ? pictureUrl(props.detail.pictureKey, 64) : null)
const glyph = computed(() => glyphFor({
  icon: props.detail.icon,
  color: props.detail.color,
  homogeneous: props.detail.homogeneous,
}))

/** How a rule for everybody at the level reads: every partner station, the members, or the public. */
const everybody = computed(() => props.audience === LendingAudience.PARTNERS
  ? t('lendingShare.scopeValues.ALL_PARTNERS')
  : t(`lendingOffer.choiceAll.${props.audience}`))

const levelLabel = computed(() => {
  if (props.detail.share.itemId != null) return t('lendingShare.levelItem')
  if (props.detail.share.artId != null) return t('lendingShare.levelArt')
  return t('lendingShare.levelInventory')
})
</script>

<template>
  <NeutralContainer>
    <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
      <div class="flex flex-col gap-1">
        <div class="flex items-center gap-2 flex-wrap">
          <PieceThumb :glyph="glyph" :picture-src="pictureSrc"/>
          <span class="font-medium">{{ label }}</span>
          <InfoBadge>{{ levelLabel }}</InfoBadge>
        </div>
        <div class="flex items-center gap-1 flex-wrap text-xs text-[var(--text-muted)]">
          <template v-if="detail.share.shareScope === 'ALL_PARTNERS'">
            {{ everybody }}
          </template>
          <template v-else-if="detail.partners.length === 0">
            {{ t('lendingShare.noPartnersNamed') }}
          </template>
          <StationBadge
              v-for="partner in detail.partners"
              :key="partner.partnerId"
              :station-name="partner.stationName"
          />
        </div>
      </div>
      <EditButton @click="$emit('edit')"/>
    </div>
  </NeutralContainer>
</template>
