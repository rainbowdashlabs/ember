/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import type {PaperEntry} from '@/api/generated/schema'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import KeyBadge from '@/components/display/KeyBadge.vue'

/** The test a sheet was printed from, its code and, where it was printed for someone, that person. */
defineProps<{
  sheet: PaperEntry
}>()

const {t} = useI18n()
</script>

<template>
  <div class="space-y-1">
    <SubHeader>{{ sheet.testTitle }}</SubHeader>
    <MutedText tag="p" size="sm">{{ t('quiz.paperEntry.code') }} <KeyBadge>{{ sheet.code }}</KeyBadge></MutedText>
    <MutedText v-if="sheet.memberName" tag="p" size="sm">{{ t('quiz.paperEntry.printedFor', {name: sheet.memberName}) }}</MutedText>
  </div>
</template>
