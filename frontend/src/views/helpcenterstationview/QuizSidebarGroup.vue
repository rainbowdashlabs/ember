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

defineProps<{
  close: () => void
}>()

const {t} = useI18n()
</script>

<template>
  <SidebarGroup :icon="['fas', 'graduation-cap']" :label="t('sidebar.quiz')"
                to="/helpcenter/org/quiz" name="help-quiz-module-overview" @navigate="close">
    <SidebarExpandableLink :icon="['fas', 'book']" name="help-quiz-catalogs"
                           to="/helpcenter/org/quiz/catalogs" prefix="/helpcenter/org/quiz/catalog" @navigate="close">
      <template #label>{{ t('sidebar.quizCatalogs') }}</template>
      <SidebarLink :icon="['fas', 'eye']" name="help-quiz-catalog-detail" to="/helpcenter/org/quiz/catalogs/0" @navigate="close">
        {{ t('sidebar.quizCatalogDetail') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'robot']" name="help-quiz-ai" to="/helpcenter/org/quiz/ai" @navigate="close">
        {{ t('sidebar.quizAi') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'robot']" name="help-quiz-catalog-generate" to="/helpcenter/org/quiz/catalogs/0/generate" @navigate="close">
        {{ t('sidebar.quizCatalogGenerate') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'robot']" name="help-quiz-catalog-agent" to="/helpcenter/org/quiz/catalogs/0/agent" @navigate="close">
        {{ t('helpCenter.questionAgent.title') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'robot']" name="help-agent-run" to="/helpcenter/org/agent/runs/0" @navigate="close">
        {{ t('helpCenter.agentRun.title') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'file-import']" name="help-quiz-catalog-import" to="/helpcenter/org/quiz/catalogs/0/import" @navigate="close">
        {{ t('sidebar.quizCatalogImport') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'star']" name="help-quiz-catalog-mc-fill" to="/helpcenter/org/quiz/catalogs/0/mc-fill" @navigate="close">
        {{ t('helpCenter.quizCatalogMcFill.title') }}
      </SidebarLink>
    </SidebarExpandableLink>
    <SidebarExpandableLink :icon="['fas', 'file-lines']" name="help-quiz-tests"
                           to="/helpcenter/org/quiz/tests" prefix="/helpcenter/org/quiz/tests" @navigate="close">
      <template #label>{{ t('sidebar.quizTests') }}</template>
      <SidebarLink :icon="['fas', 'plus']" name="help-quiz-test-create" to="/helpcenter/org/quiz/tests/create" @navigate="close">
        {{ t('sidebar.quizTestCreate') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'eye']" name="help-quiz-test-detail" to="/helpcenter/org/quiz/tests/0" @navigate="close">
        {{ t('sidebar.quizTestDetail') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'pen']" name="help-quiz-test-edit" to="/helpcenter/org/quiz/tests/0/edit" @navigate="close">
        {{ t('sidebar.quizTestEdit') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'pen']" name="help-quiz-test-take" to="/helpcenter/org/quiz/tests/0/take" @navigate="close">
        {{ t('sidebar.quizTestTake') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'star']" name="help-quiz-test-evaluate" to="/helpcenter/org/quiz/tests/0/evaluate/0" @navigate="close">
        {{ t('sidebar.quizTestEvaluate') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'print']" name="help-quiz-paper-sheets-overview" to="/helpcenter/org/quiz/paper-sheets" @navigate="close">
        {{ t('sidebar.quizPaperSheets') }}
      </SidebarLink>
      <SidebarLink :icon="['fas', 'print']" name="help-quiz-paper-entry" to="/helpcenter/org/quiz/paper/0" @navigate="close">
        {{ t('sidebar.quizPaperEntry') }}
      </SidebarLink>
    </SidebarExpandableLink>
    <SidebarLink :icon="['fas', 'square-poll-vertical']" name="help-quiz-results" to="/helpcenter/org/quiz/results" @navigate="close">
      {{ t('sidebar.quizResults') }}
    </SidebarLink>
    <SidebarLink :icon="['fas', 'brain']" name="help-quiz-training" to="/helpcenter/org/quiz/training" @navigate="close">
      {{ t('sidebar.quizTraining') }}
    </SidebarLink>
    <SidebarExpandableLink :icon="['fas', 'clipboard-check']" name="help-protocol-module-overview" to="/helpcenter/org/protocols" @navigate="close">
      <template #label>{{ t('sidebar.protocols') }}</template>
      <SidebarLink :icon="['fas', 'eye']" name="help-protocol-detail" to="/helpcenter/org/protocols/0" @navigate="close">
        {{ t('sidebar.protocolDetail') }}
      </SidebarLink>
      <SidebarExpandableLink :icon="['fas', 'list-check']" name="help-protocol-run-list" to="/helpcenter/org/protocols/runs" prefix="/helpcenter/org/protocols/runs" @navigate="close">
        <template #label>{{ t('sidebar.protocolRuns') }}</template>
        <SidebarLink :icon="['fas', 'eye']" name="help-protocol-run-detail" to="/helpcenter/org/protocols/runs/0" @navigate="close">
          {{ t('sidebar.protocolRunDetail') }}
        </SidebarLink>
        <SidebarLink :icon="['fas', 'user-check']" name="help-protocol-run-plan" to="/helpcenter/org/protocols/runs/0/plan" @navigate="close">
          {{ t('helpCenter.protocolRunPlan.title') }}
        </SidebarLink>
        <SidebarLink :icon="['fas', 'chart-bar']" name="help-protocol-evaluation" to="/helpcenter/org/protocols/runs/0/evaluation" @navigate="close">
          {{ t('sidebar.protocolEvaluation') }}
        </SidebarLink>
        <SidebarLink :icon="['fas', 'pen-to-square']" name="help-protocol-grade" to="/helpcenter/org/protocols/runs/0/grade/0" @navigate="close">
          {{ t('sidebar.protocolGrade') }}
        </SidebarLink>
      </SidebarExpandableLink>
    </SidebarExpandableLink>
  </SidebarGroup>
</template>
