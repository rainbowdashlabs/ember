/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import Alert from '@/components/feedback/Alert.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import RegenerationReviewItem from './regenerationreview/RegenerationReviewItem.vue'
import type {FailedRegeneration, ReviewedProposal} from './regenerationreview/regenerationReview'

/**
 * The questions an AI wrote again in a batch, each with its changes marked and taken by default. Closing keeps them
 * for later; only taking or discarding them ends the review.
 */
const show = defineModel<boolean>('show', {required: true})
const items = defineModel<ReviewedProposal[]>('items', {required: true})

defineProps<{
  failures: FailedRegeneration[]
  saving: boolean
}>()

const emit = defineEmits<{
  apply: []
  discard: []
  edit: [item: ReviewedProposal]
}>()

const {t} = useI18n()

const acceptedCount = computed(() => items.value.filter(item => item.accepted).length)

function change(index: number, changed: Partial<Pick<ReviewedProposal, 'accepted' | 'explanation' | 'takeExplanation'>>) {
  items.value = items.value.map((item, at) => (at === index ? {...item, ...changed} : item))
}
</script>

<template>
  <Modal v-model="show" size="xl">
    <div class="space-y-4">
      <SubHeader>{{ t('quiz.regenerate.reviewTitle') }}</SubHeader>
      <ul class="space-y-3">
        <RegenerationReviewItem
          v-for="(item, index) in items"
          :key="item.question.id"
          :item="item"
          :accepted="item.accepted"
          :explanation="item.explanation"
          :take-explanation="item.takeExplanation"
          @update:accepted="accepted => change(index, {accepted})"
          @update:explanation="explanation => change(index, {explanation})"
          @update:take-explanation="takeExplanation => change(index, {takeExplanation})"
          @edit="emit('edit', item)"
        />
      </ul>
      <Alert v-if="failures.length > 0" variant="error" data-testid="regeneration-failures">
        <p>{{ t('quiz.regenerate.failed', {count: failures.length}) }}</p>
        <p v-for="(failed, index) in failures" :key="index">{{ failed.title }}: {{ failed.reason }}</p>
      </Alert>
      <ButtonRow pair align="end">
        <SecondaryButton :disabled="saving" data-testid="regeneration-discard" @click="emit('discard')">{{ t('quiz.regenerate.discard') }}</SecondaryButton>
        <PrimaryButton :disabled="saving || acceptedCount === 0" data-testid="regeneration-apply" @click="emit('apply')">
          {{ t('quiz.regenerate.apply', {count: acceptedCount}) }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
