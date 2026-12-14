/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import SidebarGroup from '@/components/navigation/SidebarGroup.vue'
import SidebarLink from '@/components/navigation/SidebarLink.vue'
import SidebarExpandableLink from '@/components/navigation/SidebarExpandableLink.vue'
import QuizSidebarGroup from '@/views/helpcenterstationview/QuizSidebarGroup.vue'

/**
 * Help navigation for the optional station modules - everything a station can turn on, as opposed
 * to the always-present areas in {@link HelpCenterSidebar}.
 */
defineProps<{
  close: () => void
}>()

const {t} = useI18n()
</script>

<template>
  <SidebarGroup :icon="['fas', 'clipboard-user']" :label="t('sidebar.attendance')"
                to="/helpcenter/org/attendance" name="help-attendance-module-overview" @navigate="close">
    <SidebarLink :icon="['fas', 'calendar-plus']" name="help-attendance-new"
                 to="/helpcenter/org/attendance/new" @navigate="close">
      {{ t('sidebar.newAttendance') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'clipboard-user']" name="help-attendance-session"
                 to="/helpcenter/org/attendance/session" @navigate="close">
      {{ t('sidebar.attendanceSession') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'clock-rotate-left']" name="help-attendance-past"
                 to="/helpcenter/org/attendance/past" @navigate="close">
      {{ t('sidebar.pastAttendance') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'chart-line']" name="help-attendance-report"
                 to="/helpcenter/org/attendance/report" @navigate="close">
      {{ t('sidebar.attendanceReport') }}
    </SidebarLink>
    <SidebarExpandableLink :icon="['fas', 'gear']" name="help-station-attendance-config"
                           to="/helpcenter/org/attendance/config" @navigate="close">
      <template #label>{{ t('sidebar.attendanceConfig') }}</template>
      <SidebarLink :icon="['fas', 'pen']" name="help-station-attendance-config-edit"
                   to="/helpcenter/org/attendance/config/edit" @navigate="close">
        {{ t('sidebar.attendanceConfigEdit') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'wand-magic-sparkles']" name="help-station-attendance-config-wizard"
                   to="/helpcenter/org/attendance/config/wizard" @navigate="close">
        {{ t('sidebar.attendanceConfigWizard') }}
      </SidebarLink>
    </SidebarExpandableLink>
  </SidebarGroup>

  <SidebarGroup :icon="['fas', 'calendar-days']" :label="t('sidebar.events')"
                to="/helpcenter/org/events" name="help-events-module-overview" @navigate="close">
    <SidebarLink :icon="['fas', 'calendar-plus']" name="help-events-upcoming"
                 to="/helpcenter/org/events/upcoming" @navigate="close">
      {{ t('sidebar.upcomingEvents') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'layer-group']" name="help-event-group"
                 to="/helpcenter/org/events/groups/0" @navigate="close">
      {{ t('sidebar.eventGroups') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'wand-magic-sparkles']" name="help-event-group-wizard"
                 to="/helpcenter/org/events/groups/wizard" @navigate="close">
      {{ t('sidebar.eventGroupWizard') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'clipboard-list']" name="help-events-registrations"
                 to="/helpcenter/org/events/registrations" @navigate="close">
      {{ t('sidebar.pendingRegistrations') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'gears']" name="help-events"
                 to="/helpcenter/org/events" @navigate="close">
      {{ t('sidebar.manageEvents') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'pen']" name="help-event-new"
                 to="/helpcenter/org/events/new" @navigate="close">
      {{ t('sidebar.eventEdit') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'wand-magic-sparkles']" name="help-event-wizard"
                 to="/helpcenter/org/events/wizard" @navigate="close">
      {{ t('sidebar.eventWizard') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'eye']" name="help-event-detail"
                 to="/helpcenter/org/events/0" @navigate="close">
      {{ t('sidebar.eventDetail') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'share-nodes']" name="help-federated-event-detail"
                 to="/helpcenter/org/federation/events/0/1" @navigate="close">
      {{ t('helpCenter.federatedEventDetail.title') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'share-nodes']" name="help-federated-event-group"
                 to="/helpcenter/org/federation/events/0/groups/1" @navigate="close">
      {{ t('helpCenter.federatedEventGroup.title') }}
    </SidebarLink>
    <SidebarExpandableLink :icon="['fas', 'clone']" name="help-event-templates"
                           to="/helpcenter/org/events/templates"
                           prefix="/helpcenter/org/events/templates" @navigate="close">
      <template #label>{{ t('sidebar.eventTemplates') }}</template>
      <SidebarLink :icon="['fas', 'pen']" name="help-event-template-edit"
                   to="/helpcenter/org/events/templates/0" @navigate="close">
        {{ t('eventTemplates.edit') }}
      </SidebarLink>
    </SidebarExpandableLink>
  </SidebarGroup>

  <SidebarGroup :icon="['fas', 'square-poll-vertical']" :label="t('sidebar.forms')"
                to="/helpcenter/org/forms" name="help-forms-module-overview" @navigate="close">
    <SidebarLink :icon="['fas', 'plus']" name="help-forms-create"
                 to="/helpcenter/org/forms/create" @navigate="close">
      {{ t('sidebar.formsCreate') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'wand-magic-sparkles']" name="help-forms-wizard"
                 to="/helpcenter/org/forms/wizard" @navigate="close">
      {{ t('sidebar.formsWizard') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'pen']" name="help-forms-edit"
                 to="/helpcenter/org/forms/0/edit" @navigate="close">
      {{ t('sidebar.formsEdit') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'pen-to-square']" name="help-forms-fill"
                 to="/helpcenter/org/forms/0/fill" @navigate="close">
      {{ t('sidebar.formsFill') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'chart-bar']" name="help-forms-analytics"
                 to="/helpcenter/org/forms/0/analytics" @navigate="close">
      {{ t('sidebar.formsAnalytics') }}
    </SidebarLink>
  </SidebarGroup>

  <SidebarGroup :icon="['fas', 'box-open']" :label="t('sidebar.lostAndFound')"
                to="/helpcenter/org/lost-and-found" name="help-lost-and-found" @navigate="close"/>

  <SidebarGroup :icon="['fas', 'list-check']" :label="t('sidebar.checklists')"
                to="/helpcenter/org/checklist" name="help-checklist-list" @navigate="close">
    <SidebarLink :icon="['fas', 'table-columns']" name="help-checklist-detail" to="/helpcenter/org/checklist/1" @navigate="close">
      {{ t('helpCenter.checklist.detailSidebarLabel') }}
    </SidebarLink>
  </SidebarGroup>

  <SidebarGroup :icon="['fas', 'list-check']" :label="t('sidebar.procedures')"
                to="/helpcenter/org/procedures/overview" name="help-procedure-module-overview" @navigate="close">
    <SidebarLink :icon="['fas', 'list-check']" name="help-procedure-list"
                 to="/helpcenter/org/procedures" @navigate="close">
      {{ t('helpCenter.procedureList.title') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'plus']" name="help-procedure-create"
                 to="/helpcenter/org/procedures/create" @navigate="close">
      {{ t('procedures.createProcedure') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'square-check']" name="help-procedure-detail"
                 to="/helpcenter/org/procedures/0" @navigate="close">
      {{ t('helpCenter.procedureDetail.title') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'pen']" name="help-procedure-edit"
                 to="/helpcenter/org/procedures/0/edit" @navigate="close">
      {{ t('helpCenter.procedureCreate.title') }}
    </SidebarLink>
    <SidebarExpandableLink :icon="['fas', 'clone']" name="help-procedure-template-list"
                           to="/helpcenter/org/procedures/templates"
                           prefix="/helpcenter/org/procedures/templates" @navigate="close">
      <template #label>{{ t('sidebar.procedureTemplates') }}</template>
      <SidebarLink :icon="['fas', 'pen']" name="help-procedure-template-edit"
                   to="/helpcenter/org/procedures/templates/0" @navigate="close">
        {{ t('helpCenter.procedureTemplateEdit.title') }}
      </SidebarLink>
    </SidebarExpandableLink>
  </SidebarGroup>

  <QuizSidebarGroup :close="close"/>

  <SidebarGroup :icon="['fas', 'table-columns']" :label="t('sidebar.boards')"
                to="/helpcenter/org/boards" name="help-board-overview" @navigate="close">
    <SidebarLink :icon="['fas', 'gears']" name="help-board-manage" to="/helpcenter/org/boards/manage" @navigate="close">{{ t('helpCenter.boardManage.sidebarLabel') }}</SidebarLink>
    <SidebarLink :icon="['fas', 'table-columns']" name="help-board-view" to="/helpcenter/org/boards/BOARD" @navigate="close">{{ t('helpCenter.boardView.sidebarLabel') }}</SidebarLink>
    <SidebarLink :icon="['fas', 'plus']" name="help-ticket-create" to="/helpcenter/org/boards/BOARD/tickets/new" @navigate="close">{{ t('helpCenter.ticketCreate.sidebarLabel') }}</SidebarLink>
    <SidebarLink :icon="['fas', 'eye']" name="help-ticket-detail" to="/helpcenter/org/boards/BOARD/tickets/1" @navigate="close">{{ t('helpCenter.ticketDetail.sidebarLabel') }}</SidebarLink>
    <SidebarLink :icon="['fas', 'inbox']" name="help-board-backlog" to="/helpcenter/org/boards/BOARD/backlog" @navigate="close">{{ t('helpCenter.backlog.sidebarLabel') }}</SidebarLink>
    <SidebarLink :icon="['fas', 'folder']" name="help-board-archived" to="/helpcenter/org/boards/BOARD/archived" @navigate="close">{{ t('helpCenter.archived.sidebarLabel') }}</SidebarLink>
    <SidebarLink :icon="['fas', 'gear']" name="help-board-settings" to="/helpcenter/org/boards/BOARD/settings" @navigate="close">{{ t('helpCenter.boardSettings.sidebarLabel') }}</SidebarLink>
    <SidebarExpandableLink :icon="['fas', 'arrow-right-arrow-left']" name="help-federated-boards"
                           to="/helpcenter/org/federation/boards" @navigate="close">
      <template #label>{{ t('helpCenter.federatedBoards.sidebarLabel') }}</template>
      <SidebarLink :icon="['fas', 'table-columns']" name="help-federated-board-view"
                   to="/helpcenter/org/federation/boards/0/BOARD" @navigate="close">
        {{ t('helpCenter.federatedBoardView.title') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'file-lines']" name="help-federated-ticket-detail"
                   to="/helpcenter/org/federation/boards/0/BOARD/tickets/1" @navigate="close">
        {{ t('helpCenter.federatedTicketDetail.title') }}
      </SidebarLink>
    </SidebarExpandableLink>
  </SidebarGroup>

  <SidebarGroup :icon="['fas', 'book-open']" :label="t('sidebar.knowledgeBase')"
                to="/helpcenter/org/knowledge" name="help-knowledge-module-overview" @navigate="close">
    <SidebarLink :icon="['fas', 'house']" name="help-knowledge-base" to="/helpcenter/org/knowledge/browse" @navigate="close">
      {{ t('sidebar.overview') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'pen']" name="help-knowledge-editor" to="/helpcenter/org/knowledge/editor" @navigate="close">
      {{ t('sidebar.knowledgeEditor') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'arrow-right-arrow-left']" name="help-knowledge-federated" to="/helpcenter/org/knowledge/federated" @navigate="close">
      {{ t('helpCenter.federatedKb.sidebarLabel') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'file']" name="help-kb-file" to="/helpcenter/org/knowledge/file/0" @navigate="close">
      {{ t('helpCenter.kbFileView.sidebarLabel') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'clock-rotate-left']" name="help-kb-versions" to="/helpcenter/org/knowledge/file/0/versions" @navigate="close">
      {{ t('helpCenter.kbVersions.sidebarLabel') }}
    </SidebarLink>
  </SidebarGroup>

  <SidebarGroup :icon="['fas', 'file-lines']" :label="t('sidebar.pages')"
                to="/helpcenter/org/pages" name="help-pages" @navigate="close">
    <SidebarLink :icon="['fas', 'gear']" name="help-pages-settings" to="/helpcenter/org/pages/settings" @navigate="close">
      {{ t('helpCenter.publicSiteSettings.sidebarLabel') }}
    </SidebarLink>
  </SidebarGroup>
</template>
