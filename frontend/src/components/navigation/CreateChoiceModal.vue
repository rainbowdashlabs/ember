/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import BareButton from '@/components/button/BareButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import type {CreateOption} from './createChoice'

/**
 * Asks in two steps what to create and how: first the kind of thing, then, where a wizard exists for it, whether
 * to fill in the form or to be walked through it. A kind without a wizard starts the moment it is picked, and a
 * page offering a single kind opens straight on the second step.
 */
const open = defineModel<boolean>('open', {required: true})

const props = defineProps<{
  options: readonly CreateOption[]
}>()

const {t} = useI18n()

const picked = ref<CreateOption | null>(null)

watch(open, isOpen => {
  if (isOpen) picked.value = props.options.length === 1 ? props.options[0] ?? null : null
})

const title = computed(() => picked.value
  ? t('createChoice.howTitle', {what: picked.value.label})
  : t('createChoice.whatTitle'))

function start(action: () => void) {
  open.value = false
  action()
}

function pick(option: CreateOption) {
  if (option.wizard) picked.value = option
  else start(option.manual)
}

const TILE = 'w-full rounded-lg border-2 border-(--border) p-3 text-left space-y-1 hover:border-primary'
</script>

<template>
  <Modal v-model="open" size="lg">
    <div class="space-y-4" data-testid="create-choice">
      <SectionHeader>{{ title }}</SectionHeader>

      <div v-if="!picked" class="grid grid-cols-1 gap-3 sm:grid-cols-2">
        <BareButton v-for="option in options" :key="option.key" :class="TILE"
                    :data-testid="`create-option-${option.key}`" :data-onboarding="option.onboarding"
                    @click="pick(option)">
          <span class="flex items-center gap-2 font-semibold"><AppIcon :icon="option.icon"/> {{ option.label }}</span>
          <MutedText size="sm" tag="p">{{ option.description }}</MutedText>
        </BareButton>
      </div>

      <template v-else>
        <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <BareButton :class="TILE" data-testid="create-way-manual" @click="start(picked.manual)">
            <span class="flex items-center gap-2 font-semibold"><AppIcon :icon="['fas', 'pen']"/> {{ t('createChoice.manual') }}</span>
            <MutedText size="sm" tag="p">{{ t('createChoice.manualHint') }}</MutedText>
          </BareButton>
          <BareButton :class="TILE" data-testid="create-way-wizard" :data-onboarding="picked.wizardOnboarding"
                      @click="picked.wizard && start(picked.wizard)">
            <span class="flex items-center gap-2 font-semibold">
              <AppIcon :icon="['fas', 'wand-magic-sparkles']"/> {{ t('createChoice.wizard') }}
            </span>
            <MutedText size="sm" tag="p">{{ t('createChoice.wizardHint') }}</MutedText>
          </BareButton>
        </div>
        <div v-if="options.length > 1">
          <SecondaryButton :icon="['fas', 'arrow-left']" data-testid="create-choice-back" @click="picked = null">
            {{ t('common.back') }}
          </SecondaryButton>
        </div>
      </template>
    </div>
  </Modal>
</template>
