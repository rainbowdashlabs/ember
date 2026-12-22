/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import TextInput from '@/components/input/text/TextInput.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import { knowledgeBase } from '@/api'
import { describeFailure, type Failure } from '@/util/failure'
import { refOfHit, type PickedDocument } from './pickedDocuments'

/**
 * Picks wiki documents for the agent to read first: a search over the wiki the reader may see, partner shares
 * included, with each hit added by a click, and the picked ones listed with a way to take them out again.
 */
const picked = defineModel<PickedDocument[]>({ required: true })

const props = defineProps<{
  /** Shows the picked documents without a way to search or change them, as a sample does. */
  disabled?: boolean
  /** Holds one document at most; picking another replaces it. */
  single?: boolean
}>()

const { t } = useI18n()
const query = ref('')
const hits = ref<PickedDocument[]>([])
const searching = ref(false)
const failure = ref<Failure | null>(null)

async function search() {
  if (!query.value.trim() || props.disabled) return
  searching.value = true
  failure.value = null
  try {
    hits.value = (await knowledgeBase.search(query.value.trim())).map(hit => ({
      ref: refOfHit(hit),
      title: hit.file.name,
      stationName: hit.stationName ?? null,
    }))
  } catch (e: unknown) {
    failure.value = describeFailure(e, t)
  } finally {
    searching.value = false
  }
}

function add(document: PickedDocument) {
  if (picked.value.some(each => each.ref === document.ref)) return
  picked.value = props.single ? [document] : [...picked.value, document]
}

function remove(ref: string) {
  picked.value = picked.value.filter(each => each.ref !== ref)
}
</script>

<template>
  <div class="space-y-2">
    <form class="flex gap-2" @submit.prevent="search">
      <TextInput v-model="query" class="flex-1" :placeholder="t('agent.start.searchWiki')" :disabled="disabled" :data-testid="single ? 'agent-convention-search' : 'agent-wiki-search'" />
      <SecondaryButton type="submit" :icon="['fas', 'magnifying-glass']" :disabled="searching || disabled">
        {{ t('agent.start.search') }}
      </SecondaryButton>
    </form>
    <FailureAlert :failure="failure"/>
    <ul v-if="hits.length > 0" class="space-y-1" data-testid="agent-wiki-hits">
      <li v-for="hit in hits" :key="hit.ref" class="flex items-center justify-between gap-2">
        <span class="truncate">
          {{ hit.title }}
          <MutedText v-if="hit.stationName">{{ t('quiz.sources.sharedBy', {name: hit.stationName}) }}</MutedText>
        </span>
        <IconButton :icon="['fas', 'plus']" :label="t('agent.start.addDocument')" @click="add(hit)" />
      </li>
    </ul>
    <ul v-if="picked.length > 0" class="space-y-1" data-testid="agent-picked-documents">
      <li v-for="document in picked" :key="document.ref" class="flex items-center justify-between gap-2">
        <span class="truncate font-medium">{{ document.title }}</span>
        <IconButton :icon="['fas', 'xmark']" :label="t('agent.start.removeDocument')" :disabled="disabled" @click="remove(document.ref)" />
      </li>
    </ul>
  </div>
</template>
