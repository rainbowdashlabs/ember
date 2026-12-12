/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService.DocumentTemplateResponse;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService.FinanceTemplateInUse;
import dev.chojo.ember.feature.generator.service.TemplateLibrary.LibraryTemplate;
import dev.chojo.ember.owner.Owner;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Loads the entries of the {@link TemplateLibrary} into a station's own templates.
 *
 * <p>A loaded entry is a new template of the station with the loader as its author, under the entry's name or, where a
 * template in use carries it, that name counted on. An invoice or a donation receipt is loaded only by whoever sets up
 * the finances, as only they make a template draw finance documents. As a station uses one template per finance kind,
 * an entry whose kind a template in use already draws is loaded archived: it never takes the place of the template in
 * use on its own, and can be taken back into use once that one is archived.
 */
@Singleton
public class TemplateLibraryService {
    private static final Logger log = LoggerFactory.getLogger(TemplateLibraryService.class);

    private final DocumentTemplateService templates;

    @Inject
    public TemplateLibraryService(DocumentTemplateService templates) {
        this.templates = templates;
    }

    /**
     * The library as a station's template editor sees it.
     *
     * @param station         the station
     * @param managesFinances whether the caller sets up the station's finances
     * @return every entry, in the library's order
     */
    public List<LibraryEntry> entries(Owner.Station station, boolean managesFinances) {
        Set<TemplateFinanceKind> inUse = templates.financeTemplates(station).stream()
                .map(FinanceTemplateInUse::kind)
                .collect(Collectors.toSet());
        return TemplateLibrary.entries().stream()
                .map(entry -> new LibraryEntry(
                        entry.key(),
                        entry.name(),
                        entry.financeKind(),
                        mayLoad(entry, managesFinances),
                        inUse.contains(entry.financeKind())))
                .toList();
    }

    /**
     * Loads an entry into the station's templates.
     *
     * @param station         the station
     * @param key             the entry's key
     * @param authorId        the account that loads it
     * @param managesFinances whether the caller sets up the station's finances
     * @return the station's new template, archived where a template in use already draws its kind
     */
    public DocumentTemplateResponse load(Owner.Station station, String key, int authorId, boolean managesFinances) {
        var entry = TemplateLibrary.find(key).orElseThrow(DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE::raise);
        var loaded = templates.createFromLibrary(station, entry.template(), authorId, managesFinances);
        log.info("Library template {} loaded as template {} for {}", key, loaded.id(), station);
        return loaded;
    }

    private static boolean mayLoad(LibraryTemplate entry, boolean managesFinances) {
        return managesFinances || !entry.financeKind().drawsFinance();
    }

    /**
     * An entry of the library as a station's template editor sees it.
     *
     * @param key         what names it in the address it is loaded from
     * @param name        the name the station's copy starts with
     * @param financeKind which document about no member it draws
     * @param mayLoad     whether the caller may load it: an invoice or a donation receipt only who sets up the
     *                    finances
     * @param kindInUse   whether a template in use of the station already draws its finance kind, so a loaded copy
     *                    starts archived
     */
    public record LibraryEntry(
            String key, String name, TemplateFinanceKind financeKind, boolean mayLoad, boolean kindInUse) {}
}
