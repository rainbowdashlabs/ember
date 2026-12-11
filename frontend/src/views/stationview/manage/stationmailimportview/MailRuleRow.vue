/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import EditButton from '@/components/button/EditButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import {MailRuleTarget, type RuleResponse} from '@/api/generated/schema'

/** One rule, as a line somebody can read without opening it. */
const props = defineProps<{
  rule: RuleResponse
}>()

const emit = defineEmits<{
  edit: []
  delete: []
}>()

const {t} = useI18n()

const senders = computed(() => props.rule.senderPatterns.join(', '))
const toFinance = computed(() => props.rule.target === MailRuleTarget.FINANCE_INBOX)
</script>

<template>
  <div class="flex flex-wrap items-start justify-between gap-2 py-2">
    <div class="min-w-0 flex-1">
      <div class="flex flex-wrap items-center gap-2">
        <span class="text-sm font-medium">{{ rule.name }}</span>
        <InfoBadge data-testid="rule-target-badge">
          <AppIcon :icon="toFinance ? ['fas', 'coins'] : ['fas', 'folder-open']" class="mr-1"/>
          {{ t(`mailImport.rule.targetName.${rule.target}`) }}
        </InfoBadge>
        <SecondaryBadge v-if="!rule.enabled">{{ t('mailImport.state.off') }}</SecondaryBadge>
        <InfoBadge v-if="rule.readSubjectForMember">{{ t('mailImport.rule.readsSubject') }}</InfoBadge>
        <InfoBadge v-if="rule.hidden">{{ t('mailImport.rule.hidden') }}</InfoBadge>
      </div>
      <MutedText size="sm" tag="p" class="break-words">{{ t('mailImport.rule.from', {senders}) }}</MutedText>
      <MutedText size="sm" tag="p" class="break-words">
        {{ t('mailImport.rule.takes', {types: rule.acceptedTypes.join(', ')}) }}
        <template v-if="rule.attachmentNameFilter"> · {{ t('mailImport.rule.named', {name: rule.attachmentNameFilter}) }}</template>
        <template v-if="rule.subjectFilter"> · {{ t('mailImport.rule.subject', {subject: rule.subjectFilter}) }}</template>
      </MutedText>
      <MutedText size="sm" tag="p">{{ t(`mailImport.action.${rule.action}`) }}</MutedText>
    </div>
    <div class="flex shrink-0 items-center gap-1">
      <EditButton :label="t('common.edit')" @click="emit('edit')"/>
      <DeleteButton :label="t('common.delete')" @click="emit('delete')"/>
    </div>
  </div>
</template>
