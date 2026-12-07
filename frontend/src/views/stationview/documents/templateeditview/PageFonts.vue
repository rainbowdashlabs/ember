/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import FontFamilyPicker from '@/components/documents/fonts/FontFamilyPicker.vue'
import FontPreview from '@/components/documents/fonts/FontPreview.vue'
import {reachedFamily} from '@/components/documents/fonts/fontOptions'
import type {FontFamilyOption, LetterPage} from '@/api/generated/schema'
import type {LinkedFonts} from './letterFonts'

/**
 * The fonts of a letter: one family for the body, the header and the footer each, every one the
 * default font of the instance until another is picked. The fonts come from the station, its
 * association and the instance; the font pages are where they are uploaded. A header or footer that
 * prints a shared variant prints in the variant's font, so it has no picker here.
 */
const page = defineModel<LetterPage>({required: true})

const props = withDefaults(defineProps<{
  fonts: readonly FontFamilyOption[]
  defaultFamily: string
  /** The parts that print a shared variant. */
  linked?: LinkedFonts
}>(), {linked: () => ({})})

const {t} = useI18n()

const bodyFamily = computed(() => reachedFamily(props.fonts, page.value.bodyFont))

type FontKey = 'bodyFont' | 'headerFont' | 'footerFont'

const parts = computed(() => ([
  {key: 'bodyFont', label: 'documentFonts.bodyFont'},
  {key: 'headerFont', label: 'documentFonts.headerFont'},
  {key: 'footerFont', label: 'documentFonts.footerFont'},
] as const).filter(part => part.key === 'bodyFont' || !props.linked[part.key]))

function set(key: FontKey, family: string | null) {
  page.value = {...page.value, [key]: family}
}
</script>

<template>
  <div class="space-y-3" data-testid="letter-fonts">
    <div class="grid gap-3 sm:grid-cols-3">
      <FontFamilyPicker v-for="part in parts" :key="part.key" :model-value="page[part.key]" :label="t(part.label)"
                        :fonts="fonts" :default-family="defaultFamily" :test-id="`letter-${part.key}`"
                        @update:model-value="family => set(part.key, family)"/>
    </div>
    <FontPreview :family="bodyFamily" :default-family="defaultFamily"/>
  </div>
</template>
