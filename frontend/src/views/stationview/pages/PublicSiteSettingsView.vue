/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import ViewContent from '@/components/layout/ViewContent.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import SaveStatus from '@/components/feedback/SaveStatus.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import DiscoveryPanel from './publicsitesettingsview/DiscoveryPanel.vue'
import PublicKbPanel from '@/components/knowledge/PublicKbPanel.vue'
import PublicPagesPanel from './publicsitesettingsview/PublicPagesPanel.vue'
import PublicSlugPanel from './publicsitesettingsview/PublicSlugPanel.vue'
import {stationManage} from '@/api'
import {DiscoveryVisibility} from '@/api/generated/schema'
import {useSession} from '@/composables/useSession'
import {useFlashMessage} from '@/composables/useFlashMessage'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {describeFailure} from '@/util/failure'

const {t} = useI18n()
const {loaded} = useSession()

const saving = ref(false)
const {message: savedMessage, flash: flashSaved} = useFlashMessage(2000)
const initialized = ref(false)

const discoveryVisibility = ref<DiscoveryVisibility>(DiscoveryVisibility.NONE)
const discoveryDescription = ref('')
const publicKbMode = ref('OFF')
const publicPagesEnabled = ref(false)
const publicSlug = ref('')
const stationId = ref('')
const stationName = ref('')

const stationIdentifier = computed(() => publicSlug.value || stationId.value)
const publicKbUrl = computed(() => {
  if (!stationIdentifier.value) return ''
  return `${window.location.origin}/public/org/${stationIdentifier.value}/knowledge`
})
const publicPagesUrl = computed(() => {
  if (!stationIdentifier.value) return ''
  return `${window.location.origin}/public/org/${stationIdentifier.value}/page`
})

const {loading, failure, reload: loadSettings} = useAsyncLoader(async () => {
  const info = await stationManage.getStationInfo()
  stationId.value = info.id
  stationName.value = info.name
  discoveryVisibility.value = info.discoveryVisibility
  discoveryDescription.value = info.discoveryDescription ?? ''
  publicKbMode.value = info.publicKbMode
  publicPagesEnabled.value = info.publicPagesEnabled
  publicSlug.value = info.publicSlug ?? ''
  setTimeout(() => { initialized.value = true }, 50)
}, {autoLoad: false})
loading.value = true

let saveTimer: ReturnType<typeof setTimeout> | null = null

async function save() {
  saving.value = true
  failure.value = null
  try {
    await stationManage.updateStationName({
      name: stationName.value,
      discoveryVisibility: discoveryVisibility.value,
      discoveryDescription: discoveryDescription.value || undefined,
      publicKbMode: publicKbMode.value,
      publicPagesEnabled: publicPagesEnabled.value,
      publicSlug: publicSlug.value,
    })
    flashSaved(t('common.saved'))
  } catch (e) {
    failure.value = describeFailure(e, t)
  } finally {
    saving.value = false
  }
}

function debouncedSave() {
  if (!initialized.value) return
  if (saveTimer) clearTimeout(saveTimer)
  saveTimer = setTimeout(save, 600)
}

watch(
    [discoveryVisibility, discoveryDescription, publicKbMode, publicPagesEnabled, publicSlug],
    debouncedSave,
)

onMounted(() => { if (loaded.value) loadSettings() })
watch(loaded, (v) => { if (v) loadSettings() })
</script>

<template>
  <ViewContent
      :title="t('pages.pages-settings.title')"
      :subtitle="t('pages.pages-settings.subtitle')"
  >
    <div class="flex items-center justify-end mb-4">
      <SaveStatus :saving="saving" :saved="savedMessage !== ''"/>
    </div>

    <FailureAlert :failure="failure" class="mb-2"/>

    <Spinner v-if="loading" />

    <template v-if="!loading">
      <div class="space-y-4 max-w-xl">
        <DiscoveryPanel v-model:visibility="discoveryVisibility" v-model:description="discoveryDescription" data-onboarding="federation.visibility"/>
        <PublicKbPanel v-model:mode="publicKbMode" :public-url="publicKbUrl"/>
        <PublicPagesPanel v-model:enabled="publicPagesEnabled" :public-url="publicPagesUrl"/>
        <PublicSlugPanel v-model:slug="publicSlug"/>
      </div>
    </template>
  </ViewContent>
</template>

<style scoped>
.fade-enter-active, .fade-leave-active {
  transition: opacity 0.3s;
}
.fade-enter-from, .fade-leave-to {
  opacity: 0;
}
</style>
