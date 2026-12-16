/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import DecidingFieldsLayout from '../fieldsuggestions/DecidingFieldsLayout.vue'
import {memberGroups, profileFields, userTags} from '@/api'
import {useProfileAnswers} from '@/composables/useProfileAnswers'
import {ownProfileAnswers} from '@/composables/profileAnswerPorts'
import {describeFailure, type Failure} from '@/util/failure'
import type {FieldSuggestionView, MemberGroup, UserTag} from '@/api/generated/schema'
import {decodedAnswer} from '@/views/stationview/profile/fieldsuggestions/suggestedAnswer'
import type {CaredTabKind} from './caredTab'

/**
 * A member's questions that the reader's groups look after: written in place where a group may change them,
 * shown locked where it only reads them.
 *
 * <p>For a reader who may only list members this is the whole profile they reach, with the member's groups and
 * public tags above it. A reader of the register sees the profile on its own tab, so here they get only the
 * questions they may write. The server leaves exactly those open, so whatever is open is what is sent back.
 */
const props = defineProps<{
  memberId: number
  /** Whether this is the lister's whole profile or a register reader's questions to write. */
  kind: Exclude<CaredTabKind, null>
  /** Whether the reader is the member or acts for them, and so reaches the whole profile rather than some fields. */
  actsFor: boolean
}>()

const emit = defineEmits<{
  /** Answers were written, which other tabs showing them read again. */
  saved: []
}>()

const {t} = useI18n()
const answers = useProfileAnswers(ownProfileAnswers)
const {fields, valueOf, update} = answers

const groups = ref<MemberGroup[]>([])
const tags = ref<UserTag[]>([])
const failure = ref<Failure | null>(null)
const loaded = ref(false)

const showsMembership = computed(() => props.kind === 'profile')
const shown = computed(() => props.kind === 'profile'
  ? fields.value
  : fields.value.filter(field => ownProfileAnswers.canEdit(field)))
const writable = computed(() => fields.value.some(field => ownProfileAnswers.canEdit(field)))

/**
 * Reads the questions first and the answers only where there are questions: a reader whose groups look after
 * nothing of this member is refused the answers, which is the expected case and no failure.
 */
async function loadAnswers() {
  const form = await profileFields.getMemberFields(props.memberId)
  answers.apply({fields: form, values: form.length > 0 ? await profileFields.getValues(props.memberId) : []})
  loaded.value = true
}

/** Shows an approved suggestion as the answer, leaving whatever else was changed and not saved yet. */
function rereadAnswers(suggestion: FieldSuggestionView, approved: boolean) {
  if (!approved) return
  answers.settle(suggestion.fieldId, decodedAnswer(suggestion.value))
  emit('saved')
}

onMounted(async () => {
  try {
    await Promise.all([
      loadAnswers(),
      showsMembership.value
        ? Promise.all([memberGroups.getMemberGroups(props.memberId), userTags.getMemberTags(props.memberId)])
            .then(([g, tg]) => { groups.value = g; tags.value = tg })
        : Promise.resolve(),
    ])
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
})

async function save() {
  failure.value = null
  try {
    await answers.save(props.memberId)
    await loadAnswers()
    emit('saved')
  } catch (e) {
    failure.value = describeFailure(e, t)
    throw e
  }
}
</script>

<template>
  <FailureAlert :failure="failure"/>
  <NeutralContainer v-if="showsMembership && (groups.length > 0 || tags.length > 0)" class="space-y-3"
                    data-testid="cared-membership">
    <SubHeader class="text-sm">{{ t('memberDetail.groups') }}</SubHeader>
    <div class="flex flex-wrap gap-2">
      <SecondaryBadge v-for="g in groups" :key="g.id">{{ g.name }}</SecondaryBadge>
      <InfoBadge v-for="tag in tags" :key="`tag-${tag.id}`">{{ tag.name }}</InfoBadge>
    </div>
  </NeutralContainer>
  <NeutralContainer class="space-y-4" data-testid="cared-fields">
    <SubHeader class="text-sm">{{ kind === 'profile' ? t('memberDetail.fields') : t('memberDetail.tabCared') }}</SubHeader>
    <MutedText v-if="!actsFor" tag="p" size="sm" data-testid="cared-hint">
      {{ kind === 'profile' ? t('memberDetail.caredHint') : t('memberDetail.caredWriteHint') }}
    </MutedText>
    <MutedText v-if="loaded && shown.length === 0" tag="p" size="sm">{{ t('memberDetail.noCaredFields') }}</MutedText>
    <DecidingFieldsLayout v-else :member-id="memberId" :fields="shown" :get-value="valueOf"
                          :on-decided="rereadAnswers" @update="update"/>
    <SaveButton v-if="writable" data-testid="cared-save" :action="save"/>
  </NeutralContainer>
</template>
