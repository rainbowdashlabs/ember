/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import MutedText from '@/components/typography/MutedText.vue'
import type {MatchedMember} from '@/api/generated/schema'
import type {MemberPreview} from '../memberImport'
import {fieldChanges} from '../rowChoices'
import {formatDate} from '@/util/format'

/**
 * What an update writes to a member, answer by answer as old → new, and which answers the member keeps because
 * the import only fills empty ones. A former member gets their answers only, so no join date is shown for them.
 */
const props = defineProps<{
  member: MemberPreview
  target: MatchedMember
  overwrite: boolean
  fieldLabel: (fieldId: string) => string
}>()

const {t} = useI18n()

const changes = computed(() => fieldChanges(props.member, props.target, props.overwrite))
const joinDate = computed(() => {
  const after = props.member.joinDate
  if (props.target.former || !after || after === props.target.joinDate) return null
  return {before: props.target.joinDate, after, kept: !!props.target.joinDate && !props.overwrite}
})
</script>

<template>
  <div class="space-y-0.5" data-testid="update-changes">
    <div v-for="change in changes" :key="change.fieldId" data-testid="update-change" :data-kept="change.kept">
      <MutedText size="base">{{ fieldLabel(change.fieldId) }}:</MutedText>
      <template v-if="change.kept">
        {{ change.before }} <MutedText size="base">({{ t('memberImport.keptValue', {value: change.after}) }})</MutedText>
      </template>
      <template v-else>
        <span v-if="change.before" class="line-through opacity-60">{{ change.before }}</span>
        <span v-if="change.before"> → </span>{{ change.after }}
      </template>
    </div>
    <div v-if="joinDate" data-testid="update-change" :data-kept="joinDate.kept">
      <MutedText size="base">{{ t('memberImport.targetJoinDate') }}:</MutedText>
      <template v-if="joinDate.kept">
        {{ formatDate(joinDate.before!) }} <MutedText size="base">({{ t('memberImport.keptValue', {value: formatDate(joinDate.after)}) }})</MutedText>
      </template>
      <template v-else>
        <span v-if="joinDate.before" class="line-through opacity-60">{{ formatDate(joinDate.before) }}</span>
        <span v-if="joinDate.before"> → </span>{{ formatDate(joinDate.after) }}
      </template>
    </div>
    <MutedText v-if="!changes.length && !joinDate" size="base">{{ t('memberImport.nothingChanges') }}</MutedText>
  </div>
</template>
