/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import MutedText from '@/components/typography/MutedText.vue'
import Alert from '@/components/feedback/Alert.vue'
import LetterSheet from '@/components/documents/LetterSheet.vue'
import type {LetterPage} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useEditorFontArea} from '@/composables/useEditorFonts'
import PageSettings from './templateeditview/PageSettings.vue'
import {useLetterOffer} from './templateeditview/useLetterOffer'
import {DEFAULT_PAGE} from './templateeditview/templateDraft'
import type {TemplateScreens} from './templateScreens'

/**
 * The page a new letter template of a station or an association starts with: the margins, the space between the
 * text and its header and footer, the text size and the fonts for text, header and footer, with a sheet showing
 * them. Templates already written keep their own page; a new one starts with this. A font the owner no longer
 * reaches is left out when the page is read; the fields show the default font in its place, and a note above them
 * shows the fonts that were lost, so saving does not replace them unnoticed.
 */
const props = defineProps<{
  screens: TemplateScreens
}>()

const {t} = useI18n()

const page = ref<LetterPage>({...DEFAULT_PAGE})
/** The fonts in the kept page that the owner no longer reaches, which the page now shows as the default. */
const unreachable = ref<string[]>([])
const offer = useLetterOffer(props.screens, {
  language: () => null,
  forAppointments: () => false,
  extra: () => [],
  usedFamilies: () => [page.value.bodyFont ?? null, page.value.headerFont ?? null, page.value.footerFont ?? null],
})

const loader = useAsyncLoader(async () => {
  const [, kept] = await Promise.all([offer.load(), props.screens.pageDefaults.get()])
  page.value = kept.page
  unreachable.value = kept.unreachable
})

async function save() {
  const kept = await props.screens.pageDefaults.save(page.value)
  page.value = kept.page
  unreachable.value = kept.unreachable
}

const bodyFont = useEditorFontArea(() => page.value.bodyFont ?? null, () => page.value.fontSizePt)
const headerFont = useEditorFontArea(() => page.value.headerFont ?? null, () => page.value.fontSizePt)
const footerFont = useEditorFontArea(() => page.value.footerFont ?? null, () => page.value.fontSizePt)
</script>

<template>
  <ViewContent :title="t(`pages.${screens.pageDefaultsRoute}.title`)"
               :subtitle="t(`pages.${screens.pageDefaultsRoute}.subtitle`)">
    <div class="space-y-6" data-testid="letter-page-defaults">
      <Spinner v-if="loader.loading.value" size="lg"/>
      <FailureAlert :failure="loader.failure.value"/>
      <template v-if="!loader.loading.value && !loader.failure.value">
        <MutedText size="sm" tag="p">{{ t('letterPageDefaults.hint') }}</MutedText>
        <Alert v-if="unreachable.length > 0" variant="error" data-testid="letter-page-defaults-unreachable">
          {{ t('letterPageDefaults.unreachable', {fonts: unreachable.join(', ')}) }}
        </Alert>
        <PageSettings v-model="page" :fonts="offer.fonts.value" :default-family="offer.defaultFamily.value"/>
        <div class="flex justify-end">
          <SaveButton :action="save" data-testid="letter-page-defaults-save"/>
        </div>
        <LetterSheet :page="page" whole data-testid="letter-page-defaults-preview">
          <template #header>
            <p v-bind="headerFont" class="text-sm">{{ t('letterPageDefaults.sampleHeader') }}</p>
          </template>
          <div v-bind="bodyFont" class="space-y-2">
            <p>{{ t('letterPageDefaults.sampleBody') }}</p>
          </div>
          <template #footer>
            <p v-bind="footerFont" class="text-xs">{{ t('letterPageDefaults.sampleFooter') }}</p>
          </template>
        </LetterSheet>
      </template>
    </div>
  </ViewContent>
</template>
