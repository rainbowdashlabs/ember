/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import {useRouter} from 'vue-router'
import SidebarGroup from '@/components/navigation/SidebarGroup.vue'
import SidebarLink from '@/components/navigation/SidebarLink.vue'
import SidebarExpandableLink from '@/components/navigation/SidebarExpandableLink.vue'
import BaseButton from '@/components/button/BaseButton.vue'
import SearchInput from '@/components/input/text/SearchInput.vue'
import MembersSidebarGroup from '@/views/helpcenterstationview/MembersSidebarGroup.vue'
import DocumentsSidebarGroup from '@/views/helpcenterstationview/DocumentsSidebarGroup.vue'
import FinanceSidebarGroup from '@/views/helpcenterstationview/FinanceSidebarGroup.vue'
import InventorySidebarGroup from '@/views/helpcenterstationview/InventorySidebarGroup.vue'
import ModuleSidebarGroups from '@/views/helpcenterstationview/ModuleSidebarGroups.vue'
import {useHelpSearch} from '@/composables/useHelpSearch'
import {escapeHtml} from '@/util/html'
import {STEP_ORDER} from '@/views/stationview/setup/steps'

/**
 * The help center's station navigation: a search box that replaces the tree with its results
 * while a query is active, and otherwise the tree itself - the always-present areas here, the
 * optional modules in {@link ModuleSidebarGroups}.
 */
const props = defineProps<{
  close: () => void
}>()

const {t} = useI18n()
const router = useRouter()
const {query: searchQuery, results: searchResults, isSearching, clearSearch} = useHelpSearch()

function navigateToResult(path: string) {
  router.push(path)
  clearSearch()
  props.close()
}

/**
 * Wraps the matched span of a result snippet in a highlight. The surrounding text is escaped
 * here because the result is rendered as HTML, and article content is not trusted markup.
 */
function highlightSnippet(result: (typeof searchResults.value)[number]): string {
  const s = result.snippet
  const before = escapeHtml(s.substring(0, result.matchStart))
  const match = escapeHtml(s.substring(result.matchStart, result.matchEnd))
  const after = escapeHtml(s.substring(result.matchEnd))
  return `${before}<mark class="bg-amber-300 dark:bg-amber-600 text-inherit rounded-xs px-0.5">${match}</mark>${after}`
}
</script>

<template>
  <div class="px-2 pb-3">
    <SearchInput v-model="searchQuery" :placeholder="t('helpCenter.search')"/>
  </div>

  <template v-if="isSearching">
    <div v-if="searchResults.length === 0" class="px-3 py-4 text-sm text-[var(--text-muted)]">
      {{ t('helpCenter.noSearchResults') }}
    </div>
    <div v-else class="flex flex-col gap-1 px-2 pb-3">
      <BaseButton v-for="result in searchResults" :key="result.entry.route"
                  class="!text-left !block !py-2 hover:bg-[var(--bg-accent)]"
                  data-testid="help-search-result"
                  full-width
                  @click="navigateToResult(result.entry.path)">
        <div class="text-sm font-medium text-[var(--text)]">{{ result.entry.title }}</div>
        <div class="text-xs text-[var(--text-muted)] mb-1">{{ result.entry.section }}</div>
        <div class="text-xs text-[var(--text-muted)] leading-relaxed break-words"
             v-html="highlightSnippet(result)"/>
      </BaseButton>
    </div>
  </template>

  <template v-else>
    <SidebarGroup :icon="['fas', 'book']" :label="t('helpCenter.basics.sidebar')"
                  to="/helpcenter/org/basics" name="help-welcome" @navigate="close">
      <SidebarLink :icon="['fas', 'circle-info']" name="help-basics-overview"
                   to="/helpcenter/org/basics/overview" @navigate="close">
        {{ t('helpCenter.basics.sidebarOverview') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'play']" name="help-basics-videos"
                   to="/helpcenter/org/basics/videos" @navigate="close">
        {{ t('helpCenter.basics.sidebarVideos') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'shield']" name="help-basics-permissions"
                   to="/helpcenter/org/basics/permissions" @navigate="close">
        {{ t('helpCenter.basics.sidebarPermissions') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'puzzle-piece']" name="help-basics-modules"
                   to="/helpcenter/org/basics/modules" @navigate="close">
        {{ t('helpCenter.basics.sidebarModules') }}
      </SidebarLink>
      <SidebarExpandableLink :icon="['fas', 'server']" name="help-basics-hosting"
                             to="/helpcenter/org/basics/hosting"
                             prefix="/helpcenter/org/basics/hosting" @navigate="close">
        <template #label>{{ t('helpCenter.basics.sidebarHosting') }}</template>
        <SidebarLink :icon="['fas', 'sliders']" name="help-basics-hosting-configuration"
                     to="/helpcenter/org/basics/hosting/configuration" @navigate="close">
          {{ t('helpCenter.basics.sidebarHostingConfiguration') }}
        </SidebarLink>
      </SidebarExpandableLink>
      <SidebarLink :icon="['fas', 'arrow-right-arrow-left']" name="help-basics-federation"
                   to="/helpcenter/org/basics/federation" @navigate="close">
        {{ t('helpCenter.basics.sidebarFederation') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'file-signature']" name="help-basics-seals"
                   to="/helpcenter/org/basics/seals" @navigate="close">
        {{ t('helpCenter.basics.sidebarSeals') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'signature']" name="help-basics-signature"
                   to="/helpcenter/org/basics/signature" @navigate="close">
        {{ t('helpCenter.basics.sidebarSignature') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'link']" name="help-basics-account-links"
                   to="/helpcenter/org/basics/account-links" @navigate="close">
        {{ t('helpCenter.basics.sidebarAccountLinks') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'comments']" name="help-basics-messages"
                   to="/helpcenter/org/basics/messages" @navigate="close">
        {{ t('helpCenter.basics.sidebarMessages') }}
      </SidebarLink>
    </SidebarGroup>

    <SidebarGroup :icon="['fas', 'rocket']" :label="t('setup.headerTitle')" prefix="/helpcenter/org/setup"
                  to="/helpcenter/org/setup" name="help-setup-module-overview" @navigate="close">
      <SidebarLink v-for="step in STEP_ORDER" :key="step" :icon="['fas', 'circle-dot']"
                   :name="`help-station-setup-${step}`" :to="`/helpcenter/org/setup/${step}`" @navigate="close">
        {{ t(`setup.steps.${step}.label`) }}
      </SidebarLink>
    </SidebarGroup>

    <SidebarGroup :icon="['fas', 'gauge']" :label="t('sidebar.dashboard')"
                  to="/helpcenter/org/dashboard" name="help-dashboard-module-overview" @navigate="close">
      <SidebarLink :icon="['fas', 'house']" name="help-dashboard-overview"
                   to="/helpcenter/org/dashboard/overview" @navigate="close">
        {{ t('sidebar.overview') }}
      </SidebarLink>
    </SidebarGroup>

    <SidebarGroup :icon="['fas', 'clipboard-check']" :label="t('sidebar.requirements')"
                  to="/helpcenter/org/requirements" name="help-station-requirements" @navigate="close">
      <SidebarLink :icon="['fas', 'file-signature']" name="help-station-signing-all"
                   to="/helpcenter/org/signing" @navigate="close">
        {{ t('helpCenter.signing.title') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'signature']" name="help-station-signing-witness"
                   to="/helpcenter/org/signing/witness" @navigate="close">
        {{ t('helpCenter.witnessSigning.title') }}
      </SidebarLink>
    </SidebarGroup>

    <SidebarGroup :icon="['fas', 'newspaper']" :label="t('sidebar.news')"
                  to="/helpcenter/org/news" name="help-news-module-overview" @navigate="close">
      <SidebarLink :icon="['fas', 'pen']" name="help-news-create" to="/helpcenter/org/news/create" @navigate="close">
        {{ t('sidebar.newsEdit') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'eye']" name="help-news-detail" to="/helpcenter/org/news/0" @navigate="close">
        {{ t('helpCenter.newsDetail.title') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'share-nodes']" name="help-federated-news-detail"
                   to="/helpcenter/org/federation/news/0/1" @navigate="close">
        {{ t('helpCenter.federatedNewsDetail.title') }}
      </SidebarLink>
    </SidebarGroup>

    <SidebarGroup :icon="['fas', 'flag']" :label="t('sidebar.messageReports')"
                  to="/helpcenter/org/messages/reports" name="help-message-reports" @navigate="close"/>

    <SidebarGroup :icon="['fas', 'user']" :label="t('sidebar.profile')"
                  to="/helpcenter/org/profile" name="help-profile-module-overview" @navigate="close">
      <SidebarLink :icon="['fas', 'calendar-days']" name="help-profile-absences"
                   to="/helpcenter/org/profile/absences" @navigate="close">
        {{ t('sidebar.absences') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'users']" name="help-profile-managed"
                   to="/helpcenter/org/profile/managed" @navigate="close">
        {{ t('sidebar.managedProfiles') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'comments']" name="help-messages"
                   to="/helpcenter/org/messages" @navigate="close">
        {{ t('helpCenter.messages.title') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'boxes-stacked']" name="help-profile-inventory"
                   to="/helpcenter/org/profile/inventory" @navigate="close">
        {{ t('sidebar.myInventory') }}
      </SidebarLink>
      <SidebarExpandableLink :icon="['fas', 'gear']" name="help-profile-settings"
                             to="/helpcenter/org/profile/settings" prefix="/helpcenter/org/profile/settings" @navigate="close">
        <template #label>{{ t('sidebar.settings') }}</template>
        <SidebarLink :icon="['fas', 'palette']" name="help-profile-theming"
                     to="/helpcenter/org/profile/settings/theming" @navigate="close">
          {{ t('sidebar.theming') }}
        </SidebarLink>
        <SidebarLink :icon="['fas', 'desktop']" name="help-profile-sessions"
                     to="/helpcenter/org/profile/settings/sessions" @navigate="close">
          {{ t('sidebar.sessions') }}
        </SidebarLink>
        <SidebarLink :icon="['fas', 'bell']" name="help-profile-notifications"
                     to="/helpcenter/org/profile/settings/notifications" @navigate="close">
          {{ t('sidebar.notifications') }}
        </SidebarLink>
        <SidebarLink :icon="['fas', 'shield']" name="help-profile-security"
                     to="/helpcenter/org/profile/settings/security" @navigate="close">
          {{ t('sidebar.security') }}
        </SidebarLink>
      </SidebarExpandableLink>
      <SidebarLink :icon="['fas', 'palette']" name="help-profile-theme"
                   to="/helpcenter/org/profile/theme" @navigate="close">
        {{ t('helpCenter.themeUser.sidebarLabel') }}
      </SidebarLink>
    </SidebarGroup>

    <SidebarGroup :icon="['fas', 'gears']" :label="t('sidebar.station')"
                  to="/helpcenter/org/manage" name="help-manage-module-overview" @navigate="close">
      <SidebarLink :icon="['fas', 'palette']" name="help-station-theme-manage"
                   to="/helpcenter/org/manage/theme" @navigate="close">
        {{ t('helpCenter.themeManage.sidebarLabel') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'sitemap']" name="help-station-manage-cluster"
                   to="/helpcenter/org/manage/cluster" @navigate="close">
        {{ t('sidebar.stationCluster') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'comments']" name="help-station-chats"
                   to="/helpcenter/org/manage/chats" @navigate="close">
        {{ t('sidebar.stationChats') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'brain']" name="help-station-ai-settings"
                   to="/helpcenter/org/manage/ai" @navigate="close">
        {{ t('sidebar.stationAi') }}
      </SidebarLink>
      <SidebarExpandableLink :icon="['fas', 'arrow-right-arrow-left']" name="help-station-federation"
                             to="/helpcenter/org/federate" @navigate="close">
        <template #label>{{ t('helpCenter.federation.sidebarLabel') }}</template>
        <SidebarLink :icon="['fas', 'sliders']" name="help-station-federation-partner"
                     to="/helpcenter/org/federate/0" @navigate="close">
          {{ t('helpCenter.federationPartner.sidebarLabel') }}
        </SidebarLink>
        <SidebarLink :icon="['fas', 'people-group']" name="help-station-federation-groups"
                     to="/helpcenter/org/federate/groups" @navigate="close">
          {{ t('helpCenter.federationGroups.sidebarLabel') }}
        </SidebarLink>
        <SidebarLink :icon="['fas', 'people-group']" name="help-station-federation-group"
                     to="/helpcenter/org/federate/groups/0" @navigate="close">
          {{ t('helpCenter.federationGroup.sidebarLabel') }}
        </SidebarLink>
      </SidebarExpandableLink>
    </SidebarGroup>

    <SidebarGroup :icon="['fas', 'chart-line']" :label="t('sidebar.monitoring')"
                  to="/helpcenter/org/monitoring/traffic" name="help-station-traffic" @navigate="close">
      <SidebarLink :icon="['fas', 'chart-pie']" name="help-station-insights"
                   to="/helpcenter/org/monitoring/insights" @navigate="close">
        {{ t('sidebar.stationInsights') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'rss']" name="help-station-feeds"
                   to="/helpcenter/org/monitoring/feeds" @navigate="close">
        {{ t('sidebar.stationFeeds') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'hard-drive']" name="help-station-storage"
                   to="/helpcenter/org/monitoring/storage" @navigate="close">
        {{ t('sidebar.storage') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'robot']" name="help-station-agent-usage"
                   to="/helpcenter/org/monitoring/agent" @navigate="close">
        {{ t('sidebar.stationAgentUsage') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'chart-line']" name="help-station-statistics"
                   to="/helpcenter/org/monitoring/statistics" @navigate="close">
        {{ t('sidebar.statistics') }}
      </SidebarLink>
    </SidebarGroup>

    <MembersSidebarGroup :close="close"/>

    <DocumentsSidebarGroup :close="close"/>

    <FinanceSidebarGroup :close="close"/>

    <InventorySidebarGroup :close="close"/>

    <ModuleSidebarGroups :close="close"/>
  </template>
</template>
