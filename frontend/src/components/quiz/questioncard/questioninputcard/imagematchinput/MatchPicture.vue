/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import AppIcon from '@/components/display/AppIcon.vue'
import AuthImage from '@/components/display/AuthImage.vue'
import BaseButton from '@/components/button/BaseButton.vue'
import type {MatchItemView, TermView} from '@/api/generated/schema'

/**
 * One picture of a matching question with its letter, and below it the term put on it.
 *
 * <p>The picture is a button: with a term picked it takes that term. The term below it is a button too,
 * which takes the term back to the list, and with a mouse it can be carried to another picture. A
 * picture without a file shows a placeholder, so the letter still has something to stand on.
 */
const props = defineProps<{
  item: MatchItemView
  letter: string
  term: TermView | null
  /** The address of the picture through the signed-in loader, or null when it is drawn from a public one. */
  authSrc: string | null
  /** The public address of the picture, drawn with a plain image. */
  directSrc: string | null
  awaitingTerm: boolean
  hideTerm: boolean
  disabled: boolean
}>()

const emit = defineEmits<{
  place: []
  takeBack: []
  dragStart: [event: PointerEvent]
  cancel: []
}>()

const {t} = useI18n()

const pictureLabel = computed(() => props.term
  ? t('quiz.matchInput.pictureFilled', {letter: props.letter, term: props.term.text})
  : t('quiz.matchInput.pictureEmpty', {letter: props.letter}))
</script>

<template>
  <div class="flex min-w-0 flex-col gap-1">
    <BaseButton
      :data-match-item="item.id"
      :disabled="disabled"
      :aria-label="pictureLabel"
      :title="pictureLabel"
      class="!flex w-full flex-col items-stretch !p-1 border-2 bg-bg-light dark:bg-bg-dark active:!scale-100"
      :class="awaitingTerm
        ? 'border-primary ring-2 ring-primary/30 cursor-pointer'
        : term ? 'border-success' : 'border-bg-light-accent dark:border-bg-dark-accent'"
      @click="emit('place')"
      @keydown.esc="emit('cancel')"
    >
      <span class="self-start px-1 text-xs font-bold text-(--text)">{{ letter }}</span>
      <span class="flex aspect-square w-full items-center justify-center overflow-hidden rounded-theme">
        <img v-if="directSrc" :src="directSrc" alt="" draggable="false" class="h-full w-full object-contain"/>
        <AuthImage v-else-if="authSrc" :src="authSrc" alt="" draggable="false" class="h-full w-full object-contain"/>
        <span v-else class="flex flex-col items-center gap-1 text-(--text-muted)">
          <AppIcon :icon="['fas', 'image']" class="text-2xl"/>
          <span class="text-xs">{{ t('quiz.matchInput.noPicture') }}</span>
        </span>
      </span>
    </BaseButton>
    <BaseButton
      v-if="term && !hideTerm"
      :disabled="disabled"
      :aria-label="t('quiz.matchInput.takeBack', {letter, term: term.text})"
      class="w-full justify-center !py-0.5 !px-2 text-xs border border-success bg-bg-light dark:bg-bg-dark text-(--text) select-none"
      @click="emit('takeBack')"
      @pointerdown="emit('dragStart', $event)"
      @keydown.esc="emit('cancel')"
    >
      <span class="truncate">{{ term.text }}</span>
    </BaseButton>
  </div>
</template>
