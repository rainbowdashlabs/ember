/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { StationPermission } from '@/api/generated/schema'
import { useSession } from '@/composables/useSession'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ActionsMenu from '@/components/button/ActionsMenu.vue'
import DropdownMenuItem from '@/components/button/DropdownMenuItem.vue'
import MutedText from '@/components/typography/MutedText.vue'

/**
 * The bar over a selection of questions. Selecting and unselecting stay in sight, since they show
 * what the bar acts on; the actions are a row, with setting the points the one it is opened for. Starting a live
 * quiz from the selection is offered to whoever may host one.
 */
defineProps<{
  selectedCount: number
  hasMultipleChoice: boolean
  hasUncheckedAi: boolean
}>()

const emit = defineEmits<{
  selectAll: []
  deselectAll: []
  action: [action: string]
  startLive: []
}>()

const { t } = useI18n()
const { hasPermission } = useSession()
const canHostLive = computed(() => hasPermission(StationPermission.QUIZ_LIVE_HOST))
</script>

<template>
  <ButtonRow class="mb-3 p-2 rounded bg-primary/10 border border-primary/30">
    <MutedText size="sm" class="font-medium">{{ selectedCount }} {{ t('quiz.batch.selected') }}</MutedText>
    <SecondaryButton compact @click="emit('selectAll')">{{ t('quiz.batch.selectAll') }}</SecondaryButton>
    <SecondaryButton compact @click="emit('deselectAll')">{{ t('quiz.batch.deselectAll') }}</SecondaryButton>
    <span class="border-l border-primary/30 h-4"/>
    <PrimaryButton compact @click="emit('action', 'setPoints')">{{ t('quiz.batch.setPoints') }}</PrimaryButton>
    <ActionsMenu :label="t('common.actions')" test-id="question-batch-actions">
      <DropdownMenuItem :icon="['fas', 'toggle-on']" @click="emit('action', 'autoPoints')">
        {{ t('quiz.batch.toggleAutoPoints') }}
      </DropdownMenuItem>
      <DropdownMenuItem v-if="hasMultipleChoice" :icon="['fas', 'check-double']"
                        @click="emit('action', 'pointsPerCorrect')">
        {{ t('quiz.batch.setPointsPerCorrect') }}
      </DropdownMenuItem>
      <DropdownMenuItem :icon="['fas', 'tag']" @click="emit('action', 'setCategory')">
        {{ t('quiz.batch.setCategory') }}
      </DropdownMenuItem>
      <DropdownMenuItem v-if="canHostLive" :icon="['fas', 'tower-broadcast']" data-testid="question-batch-live" @click="emit('startLive')">
        {{ t('quiz.live.start.fromSelection') }}
      </DropdownMenuItem>
      <DropdownMenuItem :icon="['fas', 'arrow-right-arrow-left']" data-testid="question-batch-move" @click="emit('action', 'move')">
        {{ t('quiz.batch.move') }}
      </DropdownMenuItem>
      <DropdownMenuItem :icon="['fas', 'copy']" data-testid="question-batch-copy" @click="emit('action', 'copy')">
        {{ t('quiz.batch.copy') }}
      </DropdownMenuItem>
      <DropdownMenuItem v-if="hasUncheckedAi" :icon="['fas', 'circle-check']" @click="emit('action', 'verify')">
        {{ t('quiz.batch.verify') }}
      </DropdownMenuItem>
      <DropdownMenuItem :icon="['fas', 'wand-magic-sparkles']" @click="emit('action', 'convert')">
        {{ t('quiz.batch.convert') }}
      </DropdownMenuItem>
      <DropdownMenuItem :icon="['fas', 'magnifying-glass']" data-testid="question-batch-check" @click="emit('action', 'check')">
        {{ t('quiz.batch.check') }}
      </DropdownMenuItem>
      <DropdownMenuItem :icon="['fas', 'gauge']" data-testid="question-batch-rate" @click="emit('action', 'rate')">
        {{ t('quiz.batch.rate') }}
      </DropdownMenuItem>
      <DropdownMenuItem :icon="['fas', 'lightbulb']" data-testid="question-batch-explain" @click="emit('action', 'explain')">
        {{ t('quiz.batch.explain') }}
      </DropdownMenuItem>
      <DropdownMenuItem :icon="['fas', 'rotate']" data-testid="question-batch-regenerate" @click="emit('action', 'regenerate')">
        {{ t('quiz.batch.regenerate') }}
      </DropdownMenuItem>
    </ActionsMenu>
  </ButtonRow>
</template>
