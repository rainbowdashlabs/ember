/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import {findableTie} from '../../findableTie'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {RowAction} from '@/api/generated/schema'
import type {MemberPreview} from '../memberImport'
import {actionsOf, outcome, type OpenReason, type RowDraft} from '../rowChoices'

/**
 * What the import does with one row, and with whom: the action, the member an update writes to where the row
 * may mean several, and the person an invitation asks where several known people carry the name.
 */
const props = defineProps<{
  member: MemberPreview
  draft: RowDraft | undefined
  reason: OpenReason | null
  /** Whether creating the row anew was picked although it may be somebody with an account already. */
  doubtfulCreate: boolean
}>()

const emit = defineEmits<{
  decide: [draft: RowDraft]
}>()

const {t} = useI18n()

const match = computed(() => props.member.match!)
const settled = computed(() => outcome(props.member, props.draft))

const action = computed({
  get: () => settled.value.action ?? '',
  set: (value: string) => emit('decide', {state: match.value.state, action: value as RowAction}),
})

const chosenMember = computed({
  get: () => settled.value.member?.uid ?? '',
  set: (uid: string) => emit('decide', {state: match.value.state, action: RowAction.UPDATE, member: uid}),
})

const chosenPerson = computed({
  get: () => settled.value.person?.accountUid ?? '',
  set: (uid: string) => emit('decide', {state: match.value.state, action: RowAction.ASK_KNOWN, account: uid}),
})

const askable = computed(() => match.value.known.filter(person => person.askable))
const picksMember = computed(() => settled.value.action === RowAction.UPDATE && match.value.candidates.length > 1)
const picksPerson = computed(() => settled.value.action === RowAction.ASK_KNOWN && askable.value.length > 1)
</script>

<template>
  <div class="space-y-1 min-w-48" data-testid="row-decision">
    <SelectInput v-model="action" :aria-label="t('memberImport.actionLabel')" data-testid="row-action">
      <option v-if="!settled.action" value="" disabled>{{ t('memberImport.actionPick') }}</option>
      <option v-for="option in actionsOf(member)" :key="option" :value="option">{{ t(`memberImport.action.${option}`) }}</option>
    </SelectInput>

    <SelectInput v-if="picksMember" v-model="chosenMember" :aria-label="t('memberImport.memberPick')" data-testid="row-member">
      <option v-if="!settled.member" value="" disabled>{{ t('memberImport.memberPick') }}</option>
      <option v-for="candidate in match.candidates" :key="candidate.uid" :value="candidate.uid">
        {{ candidate.name }}{{ candidate.former ? ` (${t('memberImport.state.FORMER')})` : '' }}{{ candidate.email ? ` · ${candidate.email}` : '' }}
      </option>
    </SelectInput>

    <SelectInput v-if="picksPerson" v-model="chosenPerson" :aria-label="t('memberImport.personPick')" data-testid="row-person">
      <option v-if="!settled.person" value="" disabled>{{ t('memberImport.personPick') }}</option>
      <option v-for="person in askable" :key="person.accountUid" :value="person.accountUid">
        {{ person.name }} · {{ findableTie(t, person) }}
      </option>
    </SelectInput>

    <p v-if="reason" class="text-xs text-error" data-testid="row-open-reason">{{ t(`memberImport.open.${reason}`) }}</p>
    <p v-if="doubtfulCreate" class="text-xs text-warning" data-testid="row-create-hint">{{ t('memberImport.createHint') }}</p>
  </div>
</template>
