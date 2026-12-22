/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import ReaderPersonTabs from '@/components/documents/ReaderPersonTabs.vue'
import {useReaderPersonChoice} from '@/components/documents/readerPersonChoice'
import {useReaderPeople} from '@/composables/useReaderPeople'
import MemberResultList from './myresultsview/MemberResultList.vue'

/**
 * The reader's graded test results and those of each member in their care, one person at a time, chosen by a tab
 * with their name where there is more than one.
 */
const {t} = useI18n()

const people = useReaderPeople()
const {selected} = useReaderPersonChoice(people)
</script>

<template>
  <ViewContent :title="t('pages.quiz-results.title')" :subtitle="t('pages.quiz-results.subtitle')">
    <ReaderPersonTabs v-model="selected" :people="people" />
    <MemberResultList v-if="selected !== null" :key="selected" :member-id="selected" />
  </ViewContent>
</template>
