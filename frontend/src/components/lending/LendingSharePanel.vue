/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import LendingShareModal from '@/components/lending/LendingShareModal.vue'
import {useLendingShare} from '@/composables/useLendingShare'
import {useSession} from '@/composables/useSession'
import * as lending from '@/api/lending'
import type {ShareTarget} from '@/api/lending'
import {LendingAudience, type ShareSetting} from '@/api/generated/schema'

/**
 * What this inventory or this item is offered as at each of the three levels (partner stations, the members, the
 * public), side by side, on the screen the gear itself lives on.
 *
 * <p>It renders for nobody but a lending manager, and nowhere the station does not lend: an
 * association issues its gear rather than lending it, and its screens name no lending route. It
 * also shows nothing about gear the station does not own, where an offer could never be filled.
 */
const props = withDefaults(defineProps<{
  target: ShareTarget
  targetId: number
  targetName: string
  /** Whether this gear is the station's to lend. Gear of the body above it is not. */
  lendable?: boolean
}>(), {lendable: true})

const {t} = useI18n()
const {loaded} = useSession()
const {visible, stateLabel} = useLendingShare(() => props.lendable)
const LEVELS = [LendingAudience.PARTNERS, LendingAudience.MEMBERS, LendingAudience.PUBLIC] as const

const settings = ref<Partial<Record<LendingAudience, ShareSetting | null>>>({})
const editing = ref<LendingAudience>(LendingAudience.PARTNERS)
const editorOpen = ref(false)

async function settingOf(audience: LendingAudience): Promise<ShareSetting | null> {
  try {
    return await lending.getShare(props.target, props.targetId, audience)
  } catch {
    return null
  }
}

async function load() {
  if (!visible.value) return
  const read = await Promise.all(LEVELS.map(settingOf))
  settings.value = Object.fromEntries(LEVELS.map((audience, index) => [audience, read[index] ?? null]))
}

function edit(audience: LendingAudience) {
  editing.value = audience
  editorOpen.value = true
}

onMounted(() => {
  if (loaded.value) load()
})

watch(loaded, (isLoaded) => {
  if (isLoaded) load()
})
</script>

<template>
  <NeutralContainer v-if="visible" class="mt-4" data-testid="lending-share-panel">
    <SubHeader>{{ t('lendingShare.panelTitle') }}</SubHeader>
    <ul class="mt-2 divide-y divide-(--border)">
      <li v-for="audience in LEVELS" :key="audience" class="flex flex-col justify-between gap-2 py-2 sm:flex-row sm:items-center"
          :data-testid="`lending-share-level-${audience}`">
        <div class="flex flex-col gap-1">
          <span class="font-medium">{{ t(`lendingOffer.audience.${audience}`) }}</span>
          <MutedText data-testid="lending-share-state">{{ stateLabel(settings[audience], audience) }}</MutedText>
          <MutedText v-if="audience === LendingAudience.PARTNERS && settings[audience] && !settings[audience]?.shared">
            {{ t('lendingShare.stillPromisedHint') }}
          </MutedText>
        </div>
        <SecondaryButton :icon="['fas', 'share-nodes']" :aria-label="t('lendingShare.editLevel', {level: t(`lendingOffer.audience.${audience}`)})"
                         data-testid="lending-share-edit" @click="edit(audience)">
          {{ t('lendingShare.edit') }}
        </SecondaryButton>
      </li>
    </ul>
    <LendingShareModal
        v-model="editorOpen"
        :target="target"
        :target-id="targetId"
        :target-name="targetName"
        :audience="editing"
        @saved="load"
    />
  </NeutralContainer>
</template>
