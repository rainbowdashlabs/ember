/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    CellContentType,
    DocumentTemplateKind,
    LetterEdgePart,
    PdfFieldKind,
    TemplateFinanceKind,
    type DocumentLanguage,
    type DocumentTemplateRequest,
    type DocumentTemplateResponse,
    type LetterEdgeResponse,
    type LetterPage,
    type TemplateSigning,
} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import type {RowEditData} from '@/components/content/blockeditor/EditorRow.vue'
import {emptyRestriction, toRestriction} from '@/components/input/restriction'
import {toBlockRequests, toEditRows} from '@/util/blockSwitch'

/** What the server keeps about a saved template beside what is written in it. */
type SavedOnly = 'id' | 'version' | 'updatedAt' | 'archivedAt' | 'pdf'

/** The fields the editor holds in a shape of its own rather than as the server sends them. */
type EditorShaped = 'audience' | 'language' | 'issuerFunction' | 'header' | 'footer' | 'body' | 'signing'

/**
 * How many months a new legal template keeps its signed documents after the member has gone, as the
 * server starts it: four years, which cover the regular limitation period of a claim from the member's
 * last year.
 */
export const LEGAL_RETENTION_MONTHS = 48

/** The longest a template keeps signed documents after the member has gone, as the server allows it. */
export const MAX_RETENTION_MONTHS = 240

/**
 * A template as the editor holds it while it is written. A letter uses its header, footer and body
 * rows and the page; a PDF template the fields on its pages and the values of its form fields. Both
 * carry both, so the kind is the only thing that decides which part the screens show.
 */
export type TemplateDraft = Omit<DocumentTemplateResponse, SavedOnly | EditorShaped> & {
    audience: RestrictionSelection
    /** The language documents are written in, or null for the station's until the template is saved. */
    language: DocumentLanguage | null
    /** What the issuer does at the station, empty where nothing is set. */
    issuerFunction: string
    header: RowEditData[]
    footer: RowEditData[]
    body: RowEditData[]
    /** How signed documents are kept and sent, or null for what a new template starts with until it is changed. */
    signing: TemplateSigning | null
}

/**
 * @param draft the template in the editor
 * @returns how its signed documents are kept and sent: as set, or as a new template of its kind starts
 */
export function signingOf(draft: TemplateDraft): TemplateSigning {
    return draft.signing ?? {retentionMonths: draft.legal ? LEGAL_RETENTION_MONTHS : null, copyAttached: false}
}

const FINANCE_KINDS: readonly TemplateFinanceKind[] = [
    TemplateFinanceKind.INVOICE, TemplateFinanceKind.DONATION_RECEIPT, TemplateFinanceKind.COLLECTIVE_RECEIPT,
]

/**
 * Whether a kind of template draws a finance document, which only whoever sets up the finances chooses or changes.
 * A rental agreement is about no member too, but is no finance document.
 *
 * @param kind the kind of the template
 */
export function drawsFinance(kind: TemplateFinanceKind): boolean {
    return FINANCE_KINDS.includes(kind)
}

const SIGNING_CELLS: readonly CellContentType[] = [CellContentType.SIGNATURE, CellContentType.FILL_IN]
const SIGNING_FIELDS: readonly PdfFieldKind[] = [PdfFieldKind.SIGNATURE, PdfFieldKind.FILL_IN]

/**
 * Whether the template asks for signatures: a signature line or a line signers fill in on a letter, a signature
 * field or a field signers fill in on a PDF. A finance template carries none, and saving one that does is refused.
 *
 * @param draft the template in the editor
 */
export function templateSigns(draft: TemplateDraft): boolean {
    if (draft.kind === DocumentTemplateKind.PDF) return draft.fields.some(field => SIGNING_FIELDS.includes(field.kind))
    return rowsSign([...draft.header, ...draft.body, ...draft.footer])
}

/** Whether a cell of the rows, or of rows nested in one of their cells, asks for a signature or a filled-in line. */
function rowsSign(rows: readonly RowEditData[]): boolean {
    return rows.some(row => row.cells.some(cell => SIGNING_CELLS.includes(cell.contentType)
        || (cell.contentType === CellContentType.NESTED_ROWS && rowsSign(nestedRowsOf(cell.config)))))
}

/** The rows a nested-rows cell holds, or none where its configuration carries no list. */
function nestedRowsOf(config: Record<string, unknown>): readonly RowEditData[] {
    return Array.isArray(config.rows) ? config.rows as RowEditData[] : []
}

/** The page a new template starts with: A4 with the letterhead and footer near the paper's edges, 10 point text. */
export const DEFAULT_PAGE: LetterPage = {
    marginTopMm: 15,
    marginBottomMm: 12,
    marginLeftMm: 20,
    marginRightMm: 20,
    fontSizePt: 10,
    bodyFont: null,
    headerFont: null,
    footerFont: null,
    headerGapMm: 8,
    footerGapMm: 8,
}

/** A new template of a kind: nothing written yet, a wait of 30 days, every member as the audience. */
export function emptyDraft(kind: DocumentTemplateKind = DocumentTemplateKind.LETTER): TemplateDraft {
    return {
        kind,
        name: '',
        titlePattern: '',
        fileNamePattern: '',
        tags: [],
        hidden: false,
        keepOnArchive: false,
        legal: false,
        forAppointments: false,
        selfService: false,
        cooldownDays: 30,
        audience: emptyRestriction(),
        language: null,
        issuerId: null,
        issuerFunction: '',
        header: [],
        footer: [],
        body: [],
        page: {...DEFAULT_PAGE},
        fields: [],
        formBindings: [],
        signing: null,
        questions: [],
        headerEdgeId: null,
        footerEdgeId: null,
        financeKind: TemplateFinanceKind.NONE,
    }
}

/**
 * A new letter starting with the owner's standard header and footer, where one is set: it prints the
 * variant, shows its rows and takes its font. A PDF template or a part without a standard stays as it is.
 *
 * @param draft the new template
 * @param edges the shared headers and footers the template may print
 */
export function withDefaultEdges(draft: TemplateDraft, edges: readonly LetterEdgeResponse[]): TemplateDraft {
    if (draft.kind !== DocumentTemplateKind.LETTER) return draft
    const standard = (part: LetterEdgePart) => edges.find(edge => edge.part === part && edge.isDefault && !edge.ofAssociation)
        ?? edges.find(edge => edge.part === part && edge.isDefault)
    const header = standard(LetterEdgePart.HEADER)
    const footer = standard(LetterEdgePart.FOOTER)
    return {
        ...draft,
        headerEdgeId: header?.id ?? draft.headerEdgeId,
        header: header ? toEditRows(header.rows) : draft.header,
        footerEdgeId: footer?.id ?? draft.footerEdgeId,
        footer: footer ? toEditRows(footer.rows) : draft.footer,
        page: {
            ...draft.page,
            headerFont: header ? header.font ?? null : draft.page.headerFont,
            footerFont: footer ? footer.font ?? null : draft.page.footerFont,
        },
    }
}

/** A saved template as the editor holds it. */
export function draftOf(template: DocumentTemplateResponse): TemplateDraft {
    const {id, version, updatedAt, archivedAt, pdf, ...written} = template
    return {
        ...written,
        tags: [...template.tags],
        audience: toRestriction(template.audience),
        issuerId: template.issuerId ?? null,
        issuerFunction: template.issuerFunction ?? '',
        header: toEditRows(template.header),
        footer: toEditRows(template.footer),
        body: toEditRows(template.body),
        page: {...template.page},
        fields: template.fields.map(field => ({...field, rect: {...field.rect}})),
        formBindings: template.formBindings.map(binding => ({...binding})),
        signing: {...template.signing},
        questions: template.questions.map(question => ({...question})),
        headerEdgeId: template.headerEdgeId ?? null,
        footerEdgeId: template.footerEdgeId ?? null,
    }
}

/** The draft as the server takes it. Empty patterns are left to the server, which builds them from the name. */
export function requestOf(draft: TemplateDraft): DocumentTemplateRequest {
    return {
        ...draft,
        titlePattern: draft.titlePattern.trim() || null,
        fileNamePattern: draft.fileNamePattern.trim() || null,
        issuerFunction: draft.issuerFunction.trim() || null,
        header: toBlockRequests(draft.header),
        footer: toBlockRequests(draft.footer),
        body: toBlockRequests(draft.body),
        formBindings: draft.formBindings.filter(binding => binding.text.trim().length > 0),
    }
}
