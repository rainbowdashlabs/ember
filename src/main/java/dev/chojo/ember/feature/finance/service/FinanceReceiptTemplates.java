/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.content.entity.CellConfig;
import dev.chojo.ember.feature.content.entity.CellContentType;
import dev.chojo.ember.feature.content.entity.ContentCell;
import dev.chojo.ember.feature.content.route.BlockCellRequest;
import dev.chojo.ember.feature.content.route.BlockRowRequest;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateKind;
import dev.chojo.ember.feature.generator.entity.LetterPage;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.DocumentTemplateRequest;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService;
import dev.chojo.ember.owner.Owner;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.stream.Stream;

/**
 * The collective receipt template a holder's members draw their own donation receipts from.
 *
 * <p>A holder that may issue donation receipts and has no such template gets the station's starter template:
 * a collective receipt after the official form for money donations and membership fees, filled by the finance
 * placeholders and headed by the station's logo and name. A station gets it once; every further holder points
 * to the same template. The bookkeepers change or replace it like any other finance template.
 */
@Singleton
public class FinanceReceiptTemplates {
    /** What the starter template is called, by which a station that already has it is recognised. */
    public static final String STARTER_NAME = "Sammelbestätigung über Geldzuwendungen";

    private static final Logger log = LoggerFactory.getLogger(FinanceReceiptTemplates.class);
    private static final LetterPage PAGE = new LetterPage(15, 10, 22, 20, 10, null, null, null);
    private static final String LETTERHEAD = "**{{station.name}}**";
    // TODO the assessment period of the exemption notice ("für den letzten Veranlagungszeitraum") has no field yet
    private static final String BODY = """
            **Aussteller:** {{finance.holderName}}, {{finance.holderAddress}}

            ## Sammelbestätigung über Geldzuwendungen/Mitgliedsbeiträge {{finance.number}}

            im Sinne des § 10b des Einkommensteuergesetzes an eine der in § 5 Abs. 1 Nr. 9 des \
            Körperschaftsteuergesetzes bezeichneten Körperschaften, Personenvereinigungen oder Vermögensmassen

            **Name und Anschrift des Zuwendenden:**\\
            {{finance.recipientName}}\\
            {{finance.recipientAddress}}

            **Gesamtbetrag der Zuwendung:** {{finance.amount}} ({{finance.amountInWords}})

            **Zeitraum der Sammelbestätigung:** {{finance.year}}

            Wir sind wegen {{finance.exemptPurposes}} nach dem Freistellungsbescheid bzw. nach der Anlage zum \
            Körperschaftsteuerbescheid des Finanzamtes {{finance.taxOffice}}, StNr. {{finance.taxNumber}}, vom \
            {{finance.exemptionNoticeDate}} nach § 5 Abs. 1 Nr. 9 des Körperschaftsteuergesetzes von der \
            Körperschaftsteuer und nach § 3 Nr. 6 des Gewerbesteuergesetzes von der Gewerbesteuer befreit.

            Es wird bestätigt, dass die Zuwendung nur für {{finance.exemptPurposes}} verwendet wird.

            Es wird bestätigt, dass es sich nicht um Mitgliedsbeiträge handelt, deren Abzug nach § 10b Abs. 1 des \
            Einkommensteuergesetzes ausgeschlossen ist.

            Es wird bestätigt, dass über die in der Gesamtsumme enthaltenen Zuwendungen keine weiteren \
            Bestätigungen, weder formelle Zuwendungsbestätigungen noch Beitragsquittungen oder Ähnliches \
            ausgestellt wurden und werden.

            Es handelt sich nicht um den Verzicht auf Erstattung von Aufwendungen.

            {{finance.date}}\\
            {{finance.signatory}}

            **Anlage zur Sammelbestätigung**

            {{finance.donations}}

            **Hinweis:** Wer vorsätzlich oder grob fahrlässig eine unrichtige Zuwendungsbestätigung erstellt oder \
            veranlasst, dass Zuwendungen nicht zu den in der Zuwendungsbestätigung angegebenen steuerbegünstigten \
            Zwecken verwendet werden, haftet für die entgangene Steuer (§ 10b Abs. 4 EStG, § 9 Abs. 3 KStG, \
            § 9 Nr. 5 GewStG).

            Diese Bestätigung wird nicht als Nachweis für die steuerliche Berücksichtigung der Zuwendung \
            anerkannt, wenn das Datum des Freistellungsbescheides länger als 5 Jahre bzw. das Datum der \
            Feststellung der Einhaltung der satzungsmäßigen Voraussetzungen nach § 60a Abs. 1 AO länger als \
            3 Jahre seit Ausstellung des Bescheides zurückliegt (§ 63 Abs. 5 AO).""";

    private final DocumentTemplateService templates;
    private final FinanceHolderRepository holders;

    @Inject
    public FinanceReceiptTemplates(DocumentTemplateService templates, FinanceHolderRepository holders) {
        this.templates = templates;
        this.holders = holders;
    }

    /**
     * The starter template as the template editor sends it.
     *
     * @return the request creating it
     */
    public static DocumentTemplateRequest starter() {
        return new DocumentTemplateRequest(
                DocumentTemplateKind.LETTER,
                STARTER_NAME,
                null,
                null,
                null,
                false,
                null,
                false,
                false,
                false,
                null,
                null,
                DocumentLanguage.DE,
                null,
                null,
                List.of(new BlockRowRequest(
                        0, List.of(block(0, 20, logo()), block(1, 40, empty()), block(2, 40, text(LETTERHEAD))))),
                List.of(),
                List.of(new BlockRowRequest(0, List.of(block(0, 100, text(BODY))))),
                PAGE,
                null,
                null,
                null,
                null,
                TemplateFinanceKind.COLLECTIVE_RECEIPT);
    }

    /**
     * Refuses a receipt template that is not one of the station's own collective receipt templates in use.
     *
     * @param stationId  the station keeping the holder
     * @param templateId the template asked for, or null for none
     */
    public void requireReceiptTemplate(int stationId, @Nullable Integer templateId) {
        if (templateId == null) return;
        var template = templates
                .find(templateId)
                .filter(found -> found.owner().equals(new Owner.Station(stationId)))
                .orElseThrow(DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE::raise);
        if (template.financeKind() != TemplateFinanceKind.COLLECTIVE_RECEIPT) {
            throw FinanceRefusal.FINANCE_TEMPLATE_WRONG_KIND.raise();
        }
        if (template.archived()) throw DocumentRefusal.DOCUMENT_TEMPLATE_ARCHIVED.raise();
    }

    /**
     * Points a holder that may issue donation receipts and has no receipt template to the station's starter
     * template, creating that template when the station has none yet.
     *
     * @param holder the holder as stored
     */
    public void giveStarter(FinanceHolder holder) {
        if (!holder.mayIssueDonationReceipts() || holder.receiptTemplateId() != null) return;
        int templateId = starterOf(holder.stationId());
        holders.setReceiptTemplate(holder.id(), templateId);
        log.info("Set receipt template {} on finance holder {}", templateId, holder.id());
    }

    /**
     * The station's own collective receipt templates in use, which a holder can point to for the receipts its
     * members draw themselves.
     *
     * @param stationId the station
     * @return the templates, by their id and name
     */
    public List<FinanceDocumentService.FinanceTemplateChoice> choices(int stationId) {
        return collectiveTemplatesOf(stationId)
                .map(template -> new FinanceDocumentService.FinanceTemplateChoice(
                        template.id(), template.name(), FinanceDocumentKind.COLLECTIVE_RECEIPT))
                .toList();
    }

    private Stream<DocumentTemplate> collectiveTemplatesOf(int stationId) {
        var station = new Owner.Station(stationId);
        return templates.inUse(station).stream()
                .filter(template -> template.owner().equals(station))
                .filter(template -> template.financeKind() == TemplateFinanceKind.COLLECTIVE_RECEIPT);
    }

    private int starterOf(int stationId) {
        var station = new Owner.Station(stationId);
        return collectiveTemplatesOf(stationId)
                .filter(template -> STARTER_NAME.equals(template.name()))
                .findFirst()
                .map(template -> template.id())
                .orElseGet(() -> templates.createStarter(station, starter()).id());
    }

    private static BlockCellRequest block(int index, double widthPercent, Block block) {
        return new BlockCellRequest(
                index,
                widthPercent,
                block.type().name(),
                block.content(),
                CellConfig.MAPPER.valueToTree(block.type().emptyConfig()));
    }

    private static Block text(String markdown) {
        return new Block(CellContentType.MARKDOWN, markdown);
    }

    private static Block empty() {
        return new Block(CellContentType.EMPTY, "");
    }

    private static Block logo() {
        return new Block(CellContentType.IMAGE, ContentCell.STATION_LOGO);
    }

    /**
     * A block of the template before it is given its place.
     *
     * @param type    the kind of block
     * @param content its text, or what its picture shows
     */
    private record Block(CellContentType type, String content) {}
}
