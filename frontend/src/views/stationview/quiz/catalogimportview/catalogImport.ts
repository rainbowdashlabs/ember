/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {CatalogMetadata, CatalogTransfer, CatalogTransferCategory, DifficultyRange} from '@/api/generated/schema'
import type {ImportDraft} from '../csvimportview/quizCsvImport'

const FORMAT_VERSION = 2

export const NO_METADATA: CatalogMetadata = {language: null, source: null, author: null, license: null}

const CATALOG_FILE_EXTENSIONS = ['.json', '.zip']

/**
 * Whether a picked file is a catalog file, plain JSON or an archive with pictures, rather than a
 * sheet. A catalog file is read by the server as it stands; a sheet first has its columns mapped.
 */
export function isCatalogFile(name: string): boolean {
    const lower = name.toLowerCase()
    return CATALOG_FILE_EXTENSIONS.some(extension => lower.endsWith(extension))
}

/** The questions going in that bring a main picture of their own from the archive. */
export function draftsWithImage(drafts: ImportDraft[]): ImportDraft[] {
    return drafts.filter(draft => draft.included && !!draft.question.image)
}

/** The categories at least one of the questions going in actually refers to. */
export function usedCategories(
    categories: CatalogTransferCategory[],
    drafts: ImportDraft[],
): CatalogTransferCategory[] {
    const referenced = new Set(drafts.map(draft => draft.question.categoryKey).filter(Boolean))
    return categories.filter(category => referenced.has(category.key))
}

/**
 * Assembles what the wizard settled on into the file shape the import reads. Positions are
 * renumbered over the questions actually going in, so leaving one out closes the gap it left.
 */
export function toTransfer(
    catalog: {name: string; description: string; trainingEnabled: boolean; metadata: CatalogMetadata; aiDifficulty: DifficultyRange},
    categories: CatalogTransferCategory[],
    drafts: ImportDraft[],
): CatalogTransfer {
    return {
        formatVersion: FORMAT_VERSION,
        catalog,
        categories,
        questions: drafts.map((draft, position) => ({...draft.question, position})),
    }
}
