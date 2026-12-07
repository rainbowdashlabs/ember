/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import BareButton from '@/components/button/BareButton.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import type {LetterEdgeResponse} from '@/api/generated/schema'
import LetterEdgeStrip from '../letteredgesview/LetterEdgeStrip.vue'

/**
 * Picks what a letter's header or footer prints, each choice drawn as it would print: the letter's own part,
 * nothing, or one of the shared variants on its strip of paper. The current choice is marked; picking one
 * closes the dialog.
 */
const open = defineModel<boolean>('open', {required: true})

defineProps<{
  title: string
  /** The choice now: "own", "none" or a variant's id. */
  current: string
  edges: readonly LetterEdgeResponse[]
  /** Whether the letter may keep its own part, which an association's variant with its pictures rules out. */
  ownAllowed: boolean
}>()

const emit = defineEmits<{
  pick: [value: string]
}>()

const {t} = useI18n()

function pick(value: string) {
  emit('pick', value)
  open.value = false
}

const TILE = 'w-full rounded-lg border-2 p-3 text-left space-y-2'
</script>

<template>
  <Modal v-model="open" size="xl">
    <div class="space-y-4" data-testid="letter-edge-picker">
      <SectionHeader>{{ title }}</SectionHeader>
      <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
        <BareButton :class="[TILE, current === 'own' ? 'border-primary' : 'border-(--border)']" :disabled="!ownAllowed"
                    :aria-pressed="current === 'own'" data-testid="letter-edge-option-own" @click="pick('own')">
          <span class="flex items-center gap-2 font-semibold"><AppIcon :icon="['fas', 'pen']"/> {{ t('letterEdges.own') }}</span>
          <MutedText size="sm" tag="p">{{ t('letterEdges.ownHint') }}</MutedText>
        </BareButton>
        <BareButton :class="[TILE, current === 'none' ? 'border-primary' : 'border-(--border)']"
                    :aria-pressed="current === 'none'" data-testid="letter-edge-option-none" @click="pick('none')">
          <span class="flex items-center gap-2 font-semibold"><AppIcon :icon="['fas', 'ban']"/> {{ t('letterEdges.nothing') }}</span>
          <MutedText size="sm" tag="p">{{ t('letterEdges.nothingHint') }}</MutedText>
        </BareButton>
        <BareButton v-for="edge in edges" :key="edge.id"
                    :class="[TILE, current === String(edge.id) ? 'border-primary' : 'border-(--border)']"
                    :aria-pressed="current === String(edge.id)" :data-testid="`letter-edge-option-${edge.id}`"
                    @click="pick(String(edge.id))">
          <span class="flex min-w-0 items-center gap-2">
            <span class="truncate font-semibold">{{ edge.name }}</span>
            <SecondaryBadge v-if="edge.ofAssociation">{{ t('letterEdges.ofAssociation') }}</SecondaryBadge>
          </span>
          <LetterEdgeStrip :edge="edge" class="pointer-events-none"/>
        </BareButton>
      </div>
    </div>
  </Modal>
</template>
