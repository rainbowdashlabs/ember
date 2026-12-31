/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {findableTie} from '../../findableTie'
import MutedText from '@/components/typography/MutedText.vue'
import {RowAction, RowState} from '@/api/generated/schema'
import type {MemberPreview} from '../memberImport'
import {outcome, type RowDraft} from '../rowChoices'
import RowStateBadge from './RowStateBadge.vue'

/**
 * Whom a row means: its state, the member an update writes to, the address of the file where it differs from
 * the member's own, which an update never writes, and the known people outside the station.
 */
const props = defineProps<{
  member: MemberPreview
  draft: RowDraft | undefined
}>()

const {t} = useI18n()

const match = computed(() => props.member.match!)
const settled = computed(() => outcome(props.member, props.draft))
const target = computed(() => settled.value.action === RowAction.UPDATE ? settled.value.member : null)
const otherAddress = computed(() => {
  const email = props.member.email.trim()
  if (!target.value || !email) return null
  return email.toLowerCase() === (target.value.email ?? '').toLowerCase() ? null : email
})
const showsKnown = computed(() => match.value.state === RowState.KNOWN || match.value.state === RowState.KNOWN_NOT_ASKABLE)
</script>

<template>
  <div class="space-y-1 text-xs" data-testid="row-match">
    <RowStateBadge :state="match.state"/>
    <div v-if="target" data-testid="row-target">
      {{ t('memberImport.updates', {name: target.name}) }}
      <MutedText v-if="target.email" size="base">({{ target.email }})</MutedText>
    </div>
    <div v-if="otherAddress" class="text-warning" data-testid="row-other-address">
      {{ t('memberImport.addressKept', {email: otherAddress}) }}
    </div>
    <template v-if="showsKnown">
      <div v-for="person in match.known" :key="person.accountUid" data-testid="row-known">
        {{ person.name }}
        <MutedText size="base">· {{ findableTie(t, person) }}{{ person.askable ? '' : ` · ${t('memberImport.knownNotAskable')}` }}</MutedText>
      </div>
    </template>
  </div>
</template>
