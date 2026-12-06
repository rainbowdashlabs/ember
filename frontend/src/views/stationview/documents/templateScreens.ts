/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {associationTemplateSource, stationTemplateSource, type TemplateSource} from '@/api/documentTemplates'
import {associationFontSource, stationFontSource, type FontSource} from '@/api/documentFonts'
import {associationLetterEdgeSource, stationLetterEdgeSource, type LetterEdgeSource} from '@/api/letterEdges'

/**
 * What the template list, the template editor and the page of shared headers and footers need to know
 * about the owner they show: where its templates, fonts and headers and footers are, which pages they lead
 * to, and whether it has members of its own.
 *
 * <p>A station and an association keep templates the same way, so both use the same two screens with
 * one of these handed in. The page titles are read from the route names, under `pages.<route>`.
 */
export interface TemplateScreens {
    source: TemplateSource
    fonts: FontSource
    edges: LetterEdgeSource
    /** The route of the list of templates. */
    listRoute: string
    /** The route of the editor, which takes the template id or `new`. */
    editRoute: string
    /** The route where a station sets how it uses a template of its association, or null where the list holds none. */
    useRoute: string | null
    /** The route of the page of shared headers and footers. */
    edgesRoute: string
    /**
     * Whether the owner has members of its own: a self service audience to choose and members to look at
     * a template for. An association only offers a template; its stations choose the audience.
     */
    hasMembers: boolean
}

/** The templates of the station, and those of its association it uses. */
export const STATION_TEMPLATE_SCREENS: TemplateScreens = {
    source: stationTemplateSource,
    fonts: stationFontSource,
    edges: stationLetterEdgeSource,
    listRoute: 'documents-templates',
    editRoute: 'documents-template-edit',
    useRoute: 'documents-template-use',
    edgesRoute: 'documents-letter-edges',
    hasMembers: true,
}

/** The templates the association keeps for all its stations. */
export const ASSOCIATION_TEMPLATE_SCREENS: TemplateScreens = {
    source: associationTemplateSource,
    fonts: associationFontSource,
    edges: associationLetterEdgeSource,
    listRoute: 'cluster-document-templates',
    editRoute: 'cluster-document-template-edit',
    useRoute: null,
    edgesRoute: 'cluster-document-letter-edges',
    hasMembers: false,
}
