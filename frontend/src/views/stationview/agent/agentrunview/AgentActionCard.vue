/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref, toRaw } from 'vue'
import { useI18n } from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SuccessButton from '@/components/button/SuccessButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import AgentActionStateBadge from '@/components/agent/AgentActionStateBadge.vue'
import { AgentActionState, type AgentActionResponse } from '@/api/generated/schema'
import { formatDateTime } from '@/util/format'
import { actionEditors } from './actionEditors'

/**
 * One change the agent asked for: its preview, an edit of it while it waits, and the buttons to confirm or reject it.
 * The edit is held here from the moment the card opens, so a poll that brings the change again does not undo it.
 */
const props = defineProps<{
  action: AgentActionResponse
  /** Whether a decision on this change is on its way, which holds both buttons. */
  busy: boolean
}>()

const emit = defineEmits<{
  confirm: [payload: unknown]
  reject: []
}>()

const { t } = useI18n()

const editor = computed(() => actionEditors[props.action.tool] ?? null)
const waiting = computed(() => props.action.state === AgentActionState.PENDING)
const draft = ref<unknown>(structuredClone(toRaw(props.action.payload)))
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="agent-action">
    <div class="flex flex-wrap items-center gap-2">
      <span class="font-medium">{{ editor ? t(editor.label) : t('agent.actions.change') }}</span>
      <AgentActionStateBadge :state="action.state" />
      <MutedText v-if="action.decidedAt">{{ t('agent.actions.decidedAt', {at: formatDateTime(action.decidedAt)}) }}</MutedText>
    </div>
    <component
      :is="editor.component"
      v-if="editor"
      v-model:payload="draft"
      :result="action.result"
      :editable="waiting"
    />
    <MutedText v-else tag="p">{{ t('agent.actions.noPreview') }}</MutedText>
    <ButtonRow v-if="waiting" pair>
      <SuccessButton :icon="['fas', 'check']" :disabled="busy" data-testid="agent-action-confirm" @click="emit('confirm', editor ? draft : undefined)">
        {{ t('agent.actions.confirm') }}
      </SuccessButton>
      <SecondaryButton :icon="['fas', 'xmark']" :disabled="busy" data-testid="agent-action-reject" @click="emit('reject')">
        {{ t('agent.actions.reject') }}
      </SecondaryButton>
    </ButtonRow>
  </NeutralContainer>
</template>
