/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, nextTick, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import {quiz} from '@/api'
import type {MatchItemView} from '@/api/generated/schema'
import MutedText from '@/components/typography/MutedText.vue'
import {useFinePointer} from '@/composables/useFinePointer'
import {useTermDrag, type TermDrag} from '@/components/quiz/useTermDrag'
import TermDragGhost from '@/components/quiz/TermDragGhost.vue'
import TermChipList from './TermChipList.vue'
import MatchPicture from './imagematchinput/MatchPicture.vue'
import {
  itemLetter,
  matchItemAt,
  matchTerm,
  resolveDrop,
  toMatchView,
  unmatchTerm,
  type MatchAnswer,
} from './imagematchinput/imageMatch'

/**
 * Answers a matching question: each term is put on the picture it belongs to.
 *
 * <p>A tap or click picks a term and a second one on a picture puts it there; with a mouse or a pen a
 * term can be carried onto a picture directly. On the keyboard the terms and pictures are buttons. A
 * placed term goes back to the list when it is clicked or carried off every picture, and Escape lets
 * go of a picked term. What happened is announced to screen readers in a live region.
 *
 * <p>The configuration comes in either shape: the view a test hands out or the full one of training and
 * the public teaser, which {@link toMatchView} turns into the view. Pictures load through the signed-in
 * loader unless {@code pictureSrcOf} hands out a public address for them.
 */
const props = defineProps<{
  config: Record<string, unknown>
  disabled: boolean
  pictureSrcOf?: ((pictureKey: string) => string) | null
}>()

const answer = defineModel<MatchAnswer>('answer', {required: true})

const {t} = useI18n()
const {finePointer} = useFinePointer()

/** The width variant of each picture: tiles are small, but sharp on a dense screen. */
const PICTURE_SIZE = 512

const view = computed(() => toMatchView(props.config))
const termsById = computed<ReadonlyMap<string, {id: string; text: string}>>(() => new Map(view.value.terms.map(term => [term.id, term])))
const placedTermIds = computed(() => new Set(Object.values(answer.value.matches)))
const unplacedTerms = computed(() => view.value.terms.filter(term => !placedTermIds.value.has(term.id)))

const picked = ref<string | null>(null)
const announcement = ref('')
const grid = ref<HTMLElement | null>(null)

watch(view, () => { picked.value = null })

const {drag, start: startDrag, consumeClick} = useTermDrag(finePointer, dropTerm)

function textOf(termId: string): string {
  return termsById.value.get(termId)?.text ?? ''
}

function letterOf(itemId: string): string {
  return itemLetter(view.value.items.findIndex(item => item.id === itemId))
}

function termOn(itemId: string) {
  const termId = answer.value.matches[itemId]
  return termId ? termsById.value.get(termId) ?? null : null
}

function authSrcOf(item: MatchItemView): string | null {
  return item.pictureKey && !props.pictureSrcOf ? quiz.questionPictureUrl(item.pictureKey, PICTURE_SIZE) : null
}

function directSrcOf(item: MatchItemView): string | null {
  return item.pictureKey && props.pictureSrcOf ? props.pictureSrcOf(item.pictureKey) : null
}

function commit(next: MatchAnswer, message: string) {
  answer.value = next
  announcement.value = message
  picked.value = null
}

function putOn(itemId: string, termId: string) {
  commit(matchTerm(answer.value, itemId, termId), t('quiz.matchInput.announceMatched', {term: textOf(termId), letter: letterOf(itemId)}))
}

function returnToList(termId: string) {
  commit(unmatchTerm(answer.value, termId), t('quiz.matchInput.announceReturned', {term: textOf(termId)}))
}

/**
 * Picks a term, or lets go of it when it is picked already. A pick by keyboard moves the focus to the
 * first picture, so the pictures are the next stops on the way forward rather than behind the grid.
 */
function onPick(termId: string, byKeyboard: boolean) {
  if (props.disabled || consumeClick()) return
  picked.value = picked.value === termId ? null : termId
  announcement.value = picked.value ? t('quiz.matchInput.announcePicked', {term: textOf(termId)}) : ''
  if (picked.value && byKeyboard) focusFirstPicture()
}

async function focusFirstPicture() {
  await nextTick()
  grid.value?.querySelector<HTMLElement>('[data-match-item]')?.focus()
}

function onPlace(itemId: string) {
  if (props.disabled || !picked.value) return
  putOn(itemId, picked.value)
}

function onTakeBack(itemId: string) {
  const termId = answer.value.matches[itemId]
  if (props.disabled || consumeClick() || !termId) return
  returnToList(termId)
}

/** Lets go of a picked term without placing it. */
function cancelPick() {
  if (!picked.value) return
  picked.value = null
  announcement.value = ''
}

function onDragStart(event: PointerEvent, termId: string | undefined) {
  if (!props.disabled && termId) startDrag(event, termId)
}

/** Puts a carried term on the picture under the pointer, or back to the list when it is a placed one let go elsewhere. */
function dropTerm({termId, clientX, clientY}: TermDrag) {
  const drop = resolveDrop(answer.value, termId, matchItemAt(document.elementFromPoint(clientX, clientY)))
  if (drop.kind === 'matched') {
    commit(drop.answer, t('quiz.matchInput.announceMatched', {term: textOf(termId), letter: letterOf(drop.itemId)}))
  } else if (drop.kind === 'returned') {
    commit(drop.answer, t('quiz.matchInput.announceReturned', {term: textOf(termId)}))
  }
}
</script>

<template>
  <div class="space-y-3">
    <MutedText tag="p">{{ t('quiz.matchInput.hint') }}</MutedText>
    <ul ref="grid" class="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
      <li v-for="(item, index) in view.items" :key="item.id">
        <MatchPicture
          :item="item"
          :letter="itemLetter(index)"
          :term="termOn(item.id)"
          :auth-src="authSrcOf(item)"
          :direct-src="directSrcOf(item)"
          :awaiting-term="picked !== null"
          :hide-term="drag !== null && drag.termId === answer.matches[item.id]"
          :disabled="disabled"
          @place="onPlace(item.id)"
          @take-back="onTakeBack(item.id)"
          @drag-start="(event) => onDragStart(event, answer.matches[item.id])"
          @cancel="cancelPick"
        />
      </li>
    </ul>
    <TermChipList
      :terms="unplacedTerms"
      :picked-term-id="picked"
      :disabled="disabled"
      @pick="onPick"
      @drag-start="onDragStart"
      @cancel="cancelPick"
    />
    <p class="sr-only" role="status" aria-live="polite">{{ announcement }}</p>
    <TermDragGhost :drag="drag" :text="drag ? textOf(drag.termId) : ''"/>
  </div>
</template>
