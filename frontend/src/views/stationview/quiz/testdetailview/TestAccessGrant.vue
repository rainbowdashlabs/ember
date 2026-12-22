/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import DateTimeInput from '@/components/input/datetime/DateTimeInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import {fromMember, userTypesOf} from '@/components/input/select/memberOption'
import type {MemberLike} from '@/components/input/select/memberOption'

/**
 * Lets single members into a test, until a time or for good. Where the reader may waive a practical part and the
 * test has one, a make-up writer can be let in without it.
 */
const props = defineProps<{
  members: MemberLike[]
  /** Whether the "without practical part" box is offered: the test has a practical part and the reader manages tests. */
  offersWithoutPractical?: boolean
}>()

const emit = defineEmits<{
  grant: [memberId: number, closesAt: string | null, withoutPractical: boolean]
}>()

const {t} = useI18n()

const accessMemberId = ref('')
const accessClosesAt = ref('')
const withoutPractical = ref(false)

const options = computed(() => props.members.map(fromMember))
const userTypes = computed(() => userTypesOf(options.value))

function grantAccess() {
  const memberId = Number(accessMemberId.value)
  if (!memberId) return
  emit(
      'grant',
      memberId,
      accessClosesAt.value ? new Date(accessClosesAt.value).toISOString() : null,
      !!props.offersWithoutPractical && withoutPractical.value,
  )
  accessMemberId.value = ''
  accessClosesAt.value = ''
  withoutPractical.value = false
}
</script>

<template>
  <div class="space-y-3">
    <SubHeader>{{ t('quiz.tests.accessManagement') }}</SubHeader>
    <NeutralContainer class="space-y-3">
      <div class="flex flex-col sm:flex-row gap-3 items-start sm:items-end">
        <div class="flex-1">
          <FieldLabel hint class="mb-1">{{ t('quiz.tests.grantAccessMember') }}</FieldLabel>
          <MemberSelectInput
              v-model="accessMemberId"
              :members="options"
              :user-types="userTypes"
              :placeholder="t('quiz.tests.searchMember')"
          />
        </div>
        <div>
          <FieldLabel hint class="mb-1">{{ t('quiz.tests.accessClosesAt') }}</FieldLabel>
          <DateTimeInput v-model="accessClosesAt" />
        </div>
        <PrimaryButton :disabled="!accessMemberId" @click="grantAccess">
          {{ t('quiz.tests.grantAccess') }}
        </PrimaryButton>
      </div>
      <label v-if="offersWithoutPractical" class="flex items-center gap-2 text-sm" data-testid="grant-without-practical">
        <CheckboxInput v-model="withoutPractical" />
        <span>{{ t('quiz.practical.withoutPractical') }}</span>
      </label>
      <FieldHint v-if="offersWithoutPractical">{{ t('quiz.practical.withoutPracticalHint') }}</FieldHint>
    </NeutralContainer>
  </div>
</template>
