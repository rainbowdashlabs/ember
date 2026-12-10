/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import ViewContent from '@/components/layout/ViewContent.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import StationBadge from '@/components/badge/StationBadge.vue'
import CommentSection from '@/components/comment/CommentSection.vue'
import type { FederatedNewsData } from '@/api/generated/schema'
import { news } from '@/api'
import { partnerNewsCommentSource } from '@/api/news'
import { useConfigPanel } from '@/composables/useConfigPanel'
import { formatDateTime } from '@/util/format'
import ProseContent from '@/components/display/ProseContent.vue'
import ViaGroupBadges from '@/components/federationgroup/ViaGroupBadges.vue'
import { provideStationGroups } from '@/composables/useStationGroups'

const { t } = useI18n()
provideStationGroups()
const route = useRoute()
const router = useRouter()
const newsRoutes = useNewsRoutes()

const stationUid = ref(route.params.stationUid as string)
const newsId = ref(Number(route.params.newsId))

const { config: entry, loading, failure, reload: loadData } = useConfigPanel<FederatedNewsData | null>({
  initial: null,
  fetch: () => news.getFederatedNews(stationUid.value, newsId.value),
})

/**
 * The entry's own headline at the head of the page. The static words stand until the partner has
 * answered, and where the entry could not be fetched at all.
 */
const pageTitle = computed(() => entry.value?.title || t('pages.federated-news-detail.title'))

const commentSource = computed(() => partnerNewsCommentSource(stationUid.value, newsId.value))

watch(() => [route.params.stationUid, route.params.newsId], () => {
  stationUid.value = route.params.stationUid as string
  newsId.value = Number(route.params.newsId)
  loadData()
})
</script>

<template>
  <ViewContent
      :title="pageTitle"
      :subtitle="t('pages.federated-news-detail.subtitle')"
  >
    <div class="space-y-4">
      <SecondaryButton :icon="['fas', 'arrow-left']" compact @click="router.push({ name: newsRoutes.list })">
        {{ t('common.back') }}
      </SecondaryButton>

      <Spinner v-if="loading" size="lg" />
      <FailureAlert :failure="failure"/>

      <NeutralContainer v-if="entry" class="space-y-3">
        <div>
          <SubHeader>{{ entry.title }}</SubHeader>
          <p class="text-xs text-(--text-muted) flex items-center gap-1.5 mt-1">
            <StationBadge :station-name="t('news.partnerNews')" />
            <ViaGroupBadges :via-groups="entry.viaGroups" />
            <span>{{ entry.authorName }} &middot; {{ formatDateTime(entry.publishedAt) }}</span>
          </p>
        </div>

        <ProseContent v-html="entry.contentHtml"/>

        <div class="pt-3 border-t border-bg-light-accent dark:border-bg-dark-accent">
          <CommentSection :source="commentSource" />
        </div>
      </NeutralContainer>
    </div>
  </ViewContent>
</template>
