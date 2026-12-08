/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import { useI18n } from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import TrainingCatalogSelect from '@/views/stationview/quiz/trainingview/TrainingCatalogSelect.vue'
import TrainingProgressBar from '@/views/stationview/quiz/trainingview/TrainingProgressBar.vue'
import TrainingActiveSession from '@/views/stationview/quiz/trainingview/TrainingActiveSession.vue'
import {sessionScore} from '@/views/stationview/quiz/trainingview/trainingScore'
import TrainingFinished from '@/views/stationview/quiz/trainingview/TrainingFinished.vue'
import { emptyLabelAnswer } from '@/components/quiz/questioncard/questioninputcard/imagelabelinput/imageLabel'
import { emptyMatchAnswer } from '@/components/quiz/questioncard/questioninputcard/imagematchinput/imageMatch'
import {
  sampleExplainedFreeQuestion,
  sampleTrainingCatalogs,
  sampleTrainingFilter,
  sampleTrainingProgress,
  sampleTrainingQuestion,
  sampleTrainingVerdict,
  sampleTrainingVerdicts,
} from '@/views/helpcenter/stationview/quiz/fixtures'

const { t } = useI18n()

const FIRE_SAFETY_SELECTED: ReadonlySet<number> = new Set([1])
const MC_ORDER = [0, 1, 2]
const WATER_PICKED = new Set([0])
const NO_INPUT = new Set<number>()
const QUESTION_TOTAL = 12
</script>

<template>
  <HelpArticle :title="t('helpCenter.quiz.trainingTitle')" :subtitle="t('helpCenter.quiz.trainingSubtitle')">
    <HelpSection :title="t('helpCenter.quiz.trainingWhatIs')">
      <p>{{ t('helpCenter.quiz.trainingWhatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.trainingBoxes')">
      <p>{{ t('helpCenter.quiz.trainingBoxesText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.trainingProgressTitle')">
      <p>{{ t('helpCenter.quiz.trainingProgressText') }}</p>
      <TrainingProgressBar class="mt-3" :progress="sampleTrainingProgress[0]!" />
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.trainingStep1')">
      <p>{{ t('helpCenter.quiz.trainingStep1Text') }}</p>
      <div inert class="mt-3 space-y-6">
        <TrainingCatalogSelect
          mode="DUE"
          :filter="sampleTrainingFilter"
          chooses-mode
          :catalogs="sampleTrainingCatalogs"
          :progress="sampleTrainingProgress"
          :selected-catalog-ids="FIRE_SAFETY_SELECTED"
        />
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.trainingModes')">
      <p>{{ t('helpCenter.quiz.trainingModesText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.trainingFilter')">
      <p>{{ t('helpCenter.quiz.trainingFilterText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.trainingStep2')">
      <p>{{ t('helpCenter.quiz.trainingStep2Text') }}</p>
      <div inert class="mt-3 space-y-3">
        <TrainingActiveSession
          user-answer=""
          :user-tf-answer="null"
          :user-image-label="emptyLabelAnswer()"
          :user-image-match="emptyMatchAnswer()"
          :current-question="sampleTrainingQuestion"
          :grading="{verdict: null, failure: null, selfGraded: false, judging: false}"
          :score="sessionScore([])"
          :current-index="2"
          :questions-total="QUESTION_TOTAL"
          :progress="`3 / ${QUESTION_TOTAL}`"
          :progress-percent="25"
          :show-answer="false"
          :user-mc-selections="WATER_PICKED"
          :user-order-items="[]"
          :user-connect-pairs="{}"
          :user-fill-gaps="{}"
          :mc-display-order="MC_ORDER"
          :connect-right-order="[]"
          :connect-left-order="[]"
        />
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.trainingStep3')">
      <p>{{ t('helpCenter.quiz.trainingStep3Text') }}</p>
      <p>{{ t('helpCenter.quiz.trainingMarksText') }}</p>
      <div inert class="mt-3 space-y-3">
        <TrainingActiveSession
          user-answer=""
          :user-tf-answer="null"
          :user-image-label="emptyLabelAnswer()"
          :user-image-match="emptyMatchAnswer()"
          :current-question="sampleTrainingQuestion"
          :grading="{verdict: sampleTrainingVerdict, failure: null, selfGraded: false, judging: false}"
          :score="sessionScore([sampleTrainingVerdict])"
          :current-index="2"
          :questions-total="QUESTION_TOTAL"
          :progress="`3 / ${QUESTION_TOTAL}`"
          :progress-percent="25"
          :show-answer="true"
          :user-mc-selections="WATER_PICKED"
          :user-order-items="[]"
          :user-connect-pairs="{}"
          :user-fill-gaps="{}"
          :mc-display-order="MC_ORDER"
          :connect-right-order="[]"
          :connect-left-order="[]"
        />
      </div>
      <p class="mt-3">{{ t('helpCenter.quiz.trainingPicturesText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.trainingOwnWord')">
      <p>{{ t('helpCenter.quiz.trainingOwnWordText') }}</p>
      <div inert class="mt-3 space-y-3">
        <TrainingActiveSession
          :user-answer="t('helpCenter.quiz.trainingOwnWordAnswer')"
          :user-tf-answer="null"
          :user-image-label="emptyLabelAnswer()"
          :user-image-match="emptyMatchAnswer()"
          :current-question="sampleExplainedFreeQuestion"
          :grading="{verdict: null, failure: null, selfGraded: true, judging: false}"
          :score="sessionScore([])"
          :current-index="3"
          :questions-total="QUESTION_TOTAL"
          :progress="`4 / ${QUESTION_TOTAL}`"
          :progress-percent="33"
          :show-answer="true"
          :user-mc-selections="NO_INPUT"
          :user-order-items="[]"
          :user-connect-pairs="{}"
          :user-fill-gaps="{}"
          :mc-display-order="[]"
          :connect-right-order="[]"
          :connect-left-order="[]"
        />
      </div>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.trainingReport')">
      <p>{{ t('helpCenter.quiz.trainingReportText') }}</p>
      <p>{{ t('helpCenter.quiz.trainingReportWhere') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.quiz.trainingFinish')">
      <p>{{ t('helpCenter.quiz.trainingFinishText') }}</p>
      <TrainingFinished inert class="mt-3" :verdicts="sampleTrainingVerdicts" />
    </HelpSection>

    <HelpTip>{{ t('helpCenter.quiz.trainingTip') }}</HelpTip>
    <HelpTip>{{ t('helpCenter.quiz.trainingTeaserTip') }}</HelpTip>
  </HelpArticle>
</template>
