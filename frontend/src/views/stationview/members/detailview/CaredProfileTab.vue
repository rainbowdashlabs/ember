/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ProfileFieldsDisplay from '@/components/profilefields/ProfileFieldsDisplay.vue'
import type {LaidOutField} from '@/components/profilefields/ProfileFieldsLayout.vue'
import {memberGroups, profileFields, userTags} from '@/api'
import {useProfileAnswers} from '@/composables/useProfileAnswers'
import {ownProfileAnswers} from '@/composables/profileAnswerPorts'
import {describeFailure, type Failure} from '@/util/failure'
import {calculatedAnswer} from '@/util/profileFields'
import type {MemberGroup, UserTag} from '@/api/generated/schema'

/**
 * The profile of a member as somebody who may only list members reads it: the member's groups and public tags,
 * and the questions their groups look after. Read only; whoever writes some of them does so in the edit view.
 */
const props = defineProps<{
  memberId: number
  /** Whether the reader is the member or acts for them, and so reaches the whole profile rather than some fields. */
  actsFor: boolean
}>()

const {t} = useI18n()

const answers = useProfileAnswers(ownProfileAnswers)
const {fields, valueOf} = answers
const groups = ref<MemberGroup[]>([])
const tags = ref<UserTag[]>([])
const failure = ref<Failure | null>(null)
const loaded = ref(false)

/**
 * The answer as it is shown: worked out from another question where it does that, otherwise as it was given.
 * Only questions of the same owner are counted from, since a station and its association number theirs apart.
 */
function shownValue(field: LaidOutField): string {
  const owned = fields.value.filter(f => (f.origin ?? 'STATION') === (field.origin ?? 'STATION'))
  return calculatedAnswer(field, owned, id => {
    const source = owned.find(f => f.id === id)
    return source ? valueOf(source) : ''
  }) ?? valueOf(field)
}

/**
 * Reads the questions first and the answers only where there are questions: a reader whose groups look after
 * nothing of this member is refused the answers, which is the expected case and no failure.
 */
async function loadAnswers() {
  const form = await profileFields.getMemberFields(props.memberId)
  answers.apply({fields: form, values: form.length > 0 ? await profileFields.getValues(props.memberId) : []})
  loaded.value = true
}

onMounted(async () => {
  try {
    await Promise.all([
      loadAnswers(),
      Promise.all([memberGroups.getMemberGroups(props.memberId), userTags.getMemberTags(props.memberId)])
        .then(([g, tg]) => { groups.value = g; tags.value = tg }),
    ])
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
})
</script>

<template>
  <FailureAlert :failure="failure"/>
  <NeutralContainer v-if="groups.length > 0 || tags.length > 0" class="space-y-3" data-testid="cared-membership">
    <SubHeader class="text-sm">{{ t('memberDetail.groups') }}</SubHeader>
    <div class="flex flex-wrap gap-2">
      <SecondaryBadge v-for="g in groups" :key="g.id">{{ g.name }}</SecondaryBadge>
      <InfoBadge v-for="tag in tags" :key="`tag-${tag.id}`">{{ tag.name }}</InfoBadge>
    </div>
  </NeutralContainer>
  <NeutralContainer class="space-y-4" data-testid="cared-fields">
    <SubHeader class="text-sm">{{ t('memberDetail.fields') }}</SubHeader>
    <MutedText v-if="!actsFor" tag="p" size="sm" data-testid="cared-hint">{{ t('memberDetail.caredHint') }}</MutedText>
    <MutedText v-if="loaded && fields.length === 0" tag="p" size="sm">{{ t('memberDetail.noCaredFields') }}</MutedText>
    <ProfileFieldsDisplay v-else :fields="fields" :get-value="shownValue"/>
  </NeutralContainer>
</template>
