/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.cluster.service.ClusterProfileFieldService;
import dev.chojo.ember.feature.generator.entity.BuiltInPlaceholder;
import dev.chojo.ember.feature.generator.entity.DateFormat;
import dev.chojo.ember.feature.generator.entity.DateKind;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.DocumentTemplateDraft;
import dev.chojo.ember.feature.generator.entity.PersonField;
import dev.chojo.ember.feature.generator.entity.PersonPlaceholder;
import dev.chojo.ember.feature.generator.entity.PersonRole;
import dev.chojo.ember.feature.generator.entity.Placeholder;
import dev.chojo.ember.feature.generator.entity.PlaceholderCategory;
import dev.chojo.ember.feature.generator.entity.PlaceholderExpression;
import dev.chojo.ember.feature.generator.entity.PlaceholderKey;
import dev.chojo.ember.feature.generator.entity.PlaceholderSubgroup;
import dev.chojo.ember.feature.generator.entity.PlaceholderTokens;
import dev.chojo.ember.feature.generator.entity.PronounKey;
import dev.chojo.ember.feature.generator.entity.TemplateQuestion;
import dev.chojo.ember.feature.generator.entity.TemplateQuestionKind;
import dev.chojo.ember.feature.generator.service.OfferedFields.SectionedField;
import dev.chojo.ember.feature.generator.service.store.OwnerStores;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.owner.Owner;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The values a template of a station or an association can name, with the words the editor shows for
 * them.
 *
 * <p>Keys are English and never change; labels are in the language of the station, or of the
 * association's home station. The built-in keys are the same everywhere ({@link BuiltInPlaceholder}), the
 * association's only where there is an association to name. A profile question that holds an answer adds
 * a key for the member where it is put to the member, and one for each of the two guardians where it is
 * put to guardians ({@link OfferedFields}). The answer to a choice or a gender question lists the answers
 * it can fill in, as a filled text holds them, so a check can be ticked by one of them. A key the
 * catalogue does not hold is refused when a template is saved, so a template names only answers somebody
 * is asked for.
 *
 * <p>A station's template names the station's own questions ({@code profile.<id>}) and the questions its
 * association puts to its members ({@code associationProfile.<id>}). An association's template names the
 * association's questions only, since it is used at every station of it and only those are asked at all
 * of them; at a station a question does not reach, its value is missing like any other.
 */
@Singleton
public class PlaceholderCatalogue {
    /** The prefix of an answer of the member to a question of the station. */
    public static final String PROFILE = "profile.";

    /** The prefix of an answer of the member to a question of the association. */
    public static final String ASSOCIATION_PROFILE = "associationProfile.";

    /** How the first and the second guardian are written in front of a key. */
    public static final List<String> GUARDIANS = List.of("guardian1.", "guardian2.");

    private static final Set<PlaceholderCategory> GUARDIAN_CATEGORIES =
            Set.of(PlaceholderCategory.GUARDIAN1, PlaceholderCategory.GUARDIAN2);

    private final ProfileFieldRepository profileFields;
    private final ClusterProfileFieldService associationFields;
    private final StationRepository stations;
    private final OwnerStores stores;
    private final StationMemberRepository members;

    @Inject
    public PlaceholderCatalogue(
            ProfileFieldRepository profileFields,
            ClusterProfileFieldService associationFields,
            StationRepository stations,
            OwnerStores stores,
            StationMemberRepository members) {
        this.profileFields = profileFields;
        this.associationFields = associationFields;
        this.stations = stations;
        this.stores = stores;
        this.members = members;
    }

    /**
     * What an owner's templates are asked about.
     *
     * @param language       the language the labels are written in
     * @param station        the station's questions, none for an association
     * @param association    the association's questions, those that reach the station for a station
     * @param hasAssociation whether there is an association to name
     * @param hasGuardians   whether a guardian can be named: at a station only where a member has one, for an
     *                       association always, since any of its stations may
     * @param lends          whether the owner lends, so that its templates draw rental agreements and invoices:
     *                       a station only
     */
    private record Asked(
            DocumentLanguage language,
            OfferedFields station,
            OfferedFields association,
            boolean hasAssociation,
            boolean hasGuardians,
            boolean lends) {}

    /**
     * Every placeholder a template of the owner can name, in the order the picker shows them: by
     * category, and within the member and each guardian the values every member has before the profile
     * answers in the order of the form, the station's before the association's. The values of a loan are a
     * station's only, since only a station's template draws rental agreements and invoices. A label two of them
     * share is made distinct ({@link PlaceholderLabels}).
     *
     * @param owner the station or the association that keeps the template
     * @return the placeholders
     */
    public List<Placeholder> forOwner(Owner owner) {
        var asked = asked(owner);
        var offered = PlaceholderLabels.distinct(offered(asked));
        var out = new ArrayList<>(offered);
        out.addAll(older(asked, offered));
        out.sort(Comparator.comparing(Placeholder::category));
        if (asked.hasGuardians()) return out;
        return out.stream()
                .map(placeholder ->
                        GUARDIAN_CATEGORIES.contains(placeholder.category()) ? placeholder.notOffered() : placeholder)
                .toList();
    }

    /**
     * The keys templates wrote before every person had the same values, under the labels of what took their
     * place, known but no longer offered: the member's pronouns without a person ({@code pronoun.subject}), and
     * the answers to the birth date and the gender field as profile answers.
     */
    private static List<Placeholder> older(Asked asked, List<Placeholder> offered) {
        var byKey = new HashMap<String, Placeholder>();
        offered.forEach(placeholder -> byKey.put(placeholder.key(), placeholder));
        var out = new ArrayList<Placeholder>();
        PronounKey.all().stream()
                .filter(pronoun -> pronoun.person() == PersonRole.MEMBER)
                .forEach(pronoun -> {
                    String older =
                            pronoun.key().substring(PersonRole.MEMBER.prefix().length());
                    out.add(byKey.get(pronoun.key()).underOlderKey(older));
                });
        for (var origin : List.of(asked.station(), asked.association())) {
            String prefix = origin == asked.station() ? PROFILE : ASSOCIATION_PROFILE;
            addPersonFieldAnswers(out, byKey, origin, prefix);
        }
        return out;
    }

    /** The birth date and gender answers of one owner's form under the labels of the person's values. */
    private static void addPersonFieldAnswers(
            List<Placeholder> out, Map<String, Placeholder> byKey, OfferedFields offered, String prefix) {
        var people = new LinkedHashMap<String, PersonRole>();
        people.put("", PersonRole.MEMBER);
        for (int index = 0; index < GUARDIANS.size(); index++) {
            people.put(GUARDIANS.get(index), index == 0 ? PersonRole.GUARDIAN1 : PersonRole.GUARDIAN2);
        }
        var fields = Stream.concat(offered.member().stream(), offered.guardians().stream())
                .filter(PlaceholderCatalogue::aPersonField)
                .map(SectionedField::field)
                .distinct()
                .toList();
        people.forEach((person, role) -> fields.forEach(field -> {
            var value = field.fieldType() == FieldType.GENDER ? PersonField.GENDER : PersonField.BIRTH_DATE;
            var twin = byKey.get(PersonPlaceholder.key(role, value));
            if (twin != null) out.add(twin.underOlderKey(person + prefix + field.id()));
        }));
    }

    /** Every placeholder of the owner in the picker's order, each under the plain words of its value. */
    private static List<Placeholder> offered(Asked asked) {
        var language = asked.language();
        var out = new ArrayList<Placeholder>();
        Arrays.stream(BuiltInPlaceholder.values())
                .map(value -> value.in(language))
                .filter(placeholder ->
                        asked.hasAssociation() || placeholder.category() != PlaceholderCategory.ASSOCIATION)
                .filter(placeholder -> asked.lends() || placeholder.category() != PlaceholderCategory.LOAN)
                .forEach(out::add);
        var genders = genderAnswers(asked);
        PersonPlaceholder.all().stream()
                .filter(person -> person.field() != PersonField.GENDER || genders.isPresent())
                .map(person ->
                        person.in(language, person.field() == PersonField.GENDER ? genders.orElseThrow() : List.of()))
                .forEach(out::add);
        PronounKey.all().stream().map(pronoun -> pronoun.in(language)).forEach(out::add);
        addAnswers(out, asked.station(), PROFILE, PlaceholderSubgroup.PROFILE, language);
        addAnswers(out, asked.association(), ASSOCIATION_PROFILE, PlaceholderSubgroup.ASSOCIATION_PROFILE, language);
        out.sort(Comparator.comparing(Placeholder::category));
        return out;
    }

    /**
     * The answers of the gender field the owner's templates read, its own before the association's, or empty
     * where there is none.
     */
    private static Optional<List<String>> genderAnswers(Asked asked) {
        return Stream.of(asked.station(), asked.association())
                .flatMap(offered -> Stream.concat(offered.member().stream(), offered.guardians().stream()))
                .map(SectionedField::field)
                .filter(field -> field.fieldType() == FieldType.GENDER)
                .map(OfferedFields.Question::options)
                .findFirst();
    }

    /**
     * Whether a profile field stands among the values every person has instead of among the profile answers:
     * the birth date and the gender, which the station asks once.
     */
    private static boolean aPersonField(SectionedField sectioned) {
        var type = sectioned.field().fieldType();
        return type == FieldType.BIRTH_DATE || type == FieldType.GENDER;
    }

    private static void addAnswers(
            List<Placeholder> out,
            OfferedFields offered,
            String prefix,
            PlaceholderSubgroup subgroup,
            DocumentLanguage language) {
        offered.member().stream()
                .filter(field -> !aPersonField(field))
                .forEach(field -> out.add(answer(field, prefix, PlaceholderCategory.MEMBER, subgroup, language)));
        for (int index = 0; index < GUARDIANS.size(); index++) {
            String guardian = GUARDIANS.get(index) + prefix;
            var category = PlaceholderCategory.guardian(index);
            offered.guardians().stream()
                    .filter(field -> !aPersonField(field))
                    .forEach(field -> out.add(answer(field, guardian, category, subgroup, language)));
        }
    }

    /**
     * @param owner the station or the association that keeps the template
     * @return the language the labels of its catalogue are written in: the station's, or that of the
     *         association's home station
     */
    public DocumentLanguage language(Owner owner) {
        return DocumentLanguage.of(
                switch (owner) {
                    case Owner.Station station -> languageOf(station.stationId());
                    case Owner.Association association -> languageOf(stores.libraryOf(association));
                    case Owner.Instance ignored -> "de";
                });
    }

    private Asked asked(Owner owner) {
        var language = language(owner);
        return switch (owner) {
            case Owner.Station station -> {
                int stationId = station.stationId();
                yield new Asked(
                        language,
                        OfferedFields.of(
                                profileFields.findByStation(stationId),
                                profileFields.findAssignmentsByStation(stationId)),
                        OfferedFields.reaching(Arrays.stream(ProfileFieldScope.values())
                                .flatMap(role -> associationFields.findForStation(stationId, role).stream())
                                .toList()),
                        stores.associationOf(stationId).isPresent(),
                        members.hasGuardians(stationId),
                        true);
            }
            case Owner.Association association ->
                new Asked(
                        language,
                        OfferedFields.NONE,
                        OfferedFields.ofAssociation(
                                associationFields.findByCluster(association.clusterId()),
                                associationFields.findAssignmentsByCluster(association.clusterId())),
                        true,
                        true,
                        false);
            case Owner.Instance ignored ->
                new Asked(language, OfferedFields.NONE, OfferedFields.NONE, false, true, false);
        };
    }

    /**
     * The placeholder of an answer to a profile question, below the profile of the member or a guardian
     * and below the heading the question stands under on the form.
     */
    private static Placeholder answer(
            SectionedField sectioned,
            String prefix,
            PlaceholderCategory category,
            PlaceholderSubgroup subgroup,
            DocumentLanguage language) {
        var field = sectioned.field();
        String who = category.word(language);
        var path = new ArrayList<>(List.of(who, subgroup.word(language)));
        if (sectioned.section() != null) path.add(sectioned.section());
        path.add(field.name());
        boolean member = category == PlaceholderCategory.MEMBER;
        return new Placeholder(
                prefix + field.id(),
                member ? field.name() : who + ": " + field.name(),
                category,
                List.copyOf(path),
                false,
                false,
                DateKind.of(field.fieldType()),
                field.options());
    }

    /**
     * The placeholders of an owner by key.
     *
     * @param owner the station or the association that keeps the template
     * @return every placeholder, keyed
     */
    public Map<String, Placeholder> byKey(Owner owner) {
        var keyed = new LinkedHashMap<String, Placeholder>();
        forOwner(owner).forEach(placeholder -> keyed.putIfAbsent(placeholder.key(), placeholder));
        return keyed;
    }

    /**
     * The placeholders of an owner together with the answers one template asks for, which only that
     * template can name.
     *
     * @param known     the placeholders of the owner by key
     * @param questions the questions of the template
     * @param language  the language the labels are written in
     * @return every placeholder the template can name, keyed
     */
    public static Map<String, Placeholder> withQuestions(
            Map<String, Placeholder> known, List<TemplateQuestion> questions, DocumentLanguage language) {
        if (questions.isEmpty()) return known;
        var all = new ArrayList<>(known.values());
        String category = PlaceholderCategory.QUESTION.word(language);
        for (var question : questions) {
            all.add(new Placeholder(
                    question.placeholderKey(),
                    question.label(),
                    PlaceholderCategory.QUESTION,
                    List.of(category, question.label()),
                    false,
                    false,
                    question.kind() == TemplateQuestionKind.DATE ? DateKind.DATE : null));
        }
        var keyed = new LinkedHashMap<String, Placeholder>();
        PlaceholderLabels.distinct(all).forEach(placeholder -> keyed.put(placeholder.key(), placeholder));
        return keyed;
    }

    /**
     * Refuses a question the author names like another question of the template or like a value the owner's
     * templates can name, whatever the case, so no two placeholders of a template carry one name. Only what the
     * author adds or renames now is held to it: a question whose key is new or whose label changed. A clash that
     * was already stored, or one a value added to the catalogue later brought about, stays and is only shown
     * distinguished ({@link PlaceholderLabels}). A value is compared by its own words.
     *
     * @param owner     the station or the association that keeps the template
     * @param questions the questions of the template as they are to be saved
     * @param stored    the questions as they were saved before, none for a new template
     */
    public void requireQuestionLabelsFree(
            Owner owner, List<TemplateQuestion> questions, List<TemplateQuestion> stored) {
        var before = new HashMap<String, String>();
        stored.forEach(question -> before.put(question.key(), PlaceholderLabels.compared(question.label())));
        var changed = questions.stream()
                .filter(question ->
                        !PlaceholderLabels.compared(question.label()).equals(before.get(question.key())))
                .toList();
        if (changed.isEmpty()) return;
        for (var question : changed) {
            String label = PlaceholderLabels.compared(question.label());
            boolean twice = questions.stream()
                    .filter(other -> other != question)
                    .anyMatch(other -> PlaceholderLabels.compared(other.label()).equals(label));
            if (twice) throw labelTaken(question);
        }
        var taken = takenLabels(owner);
        for (var question : changed) {
            if (taken.contains(PlaceholderLabels.compared(question.label()))) throw labelTaken(question);
        }
    }

    /**
     * @param owner the station or the association that keeps the template
     * @return the labels of the owner's values as they are compared with a question's: in lower case without
     *         surrounding blanks, before anything distinguishes two of them
     */
    public Set<String> takenLabels(Owner owner) {
        return offered(asked(owner)).stream()
                .map(placeholder -> PlaceholderLabels.compared(placeholder.label()))
                .collect(Collectors.toSet());
    }

    private static RefusalResponse labelTaken(TemplateQuestion question) {
        return DocumentRefusal.DOCUMENT_TEMPLATE_QUESTION_LABEL_TAKEN.raise(RefusalDetail.text(question.label()));
    }

    /**
     * The answers of the member to profile questions a template of the owner can name, which an import
     * recognises by the name of their question.
     *
     * @param owner the station or the association that keeps the template
     * @return the placeholders in the order of the member's form, labelled with the name of the question as
     *         it is, without what distinguishes two of the same name
     */
    public List<Placeholder> answerable(Owner owner) {
        return offered(asked(owner)).stream()
                .filter(placeholder -> placeholder.category() == PlaceholderCategory.MEMBER)
                .filter(placeholder -> placeholder.key().startsWith(PROFILE)
                        || placeholder.key().startsWith(ASSOCIATION_PROFILE))
                .toList();
    }

    /**
     * Refuses a template naming a placeholder its owner does not have, or a function of placeholders
     * written wrongly or naming one, a legal one naming the name a
     * member is called by, one naming the values of an appointment without being meant for
     * appointments, where they would never be filled, one using the values of a finance document without
     * drawing one, one using the values of a loan without drawing a rental agreement or an invoice, and one
     * giving a format that cannot print its value: a format to a value that holds no date, or one that is no
     * ready-made format and no valid own one, or one with a time of day for a date without.
     *
     * @param owner the station or the association that keeps the template
     * @param draft the template
     */
    public void requireKnown(Owner owner, DocumentTemplateDraft draft) {
        var used = wellFormedKeys(expressionsOf(
                draft.titlePattern(),
                draft.fileNamePattern(),
                Stream.concat(draft.content().texts(), TemplateQuestion.suggestions(draft.questions()).stream())));
        if (used.isEmpty()) return;
        var known = withQuestions(byKey(owner), draft.questions(), draft.language());
        for (String key : used) {
            var written = PlaceholderKey.parse(key);
            var placeholder = known.get(written.base());
            if (placeholder == null) {
                throw DocumentRefusal.DOCUMENT_TEMPLATE_PLACEHOLDER_UNKNOWN.raise(RefusalDetail.text(key));
            }
            if (placeholder.eventOnly() && !draft.forAppointments()) {
                throw DocumentRefusal.DOCUMENT_TEMPLATE_APPOINTMENT_VALUES_OUTSIDE.raise(
                        RefusalDetail.text(placeholder.label()));
            }
            if (placeholder.category() == PlaceholderCategory.FINANCE
                    && !draft.financeKind().drawsFinance()) {
                throw FinanceRefusal.FINANCE_VALUES_OUTSIDE.raise(RefusalDetail.text(placeholder.label()));
            }
            if (placeholder.category() == PlaceholderCategory.LOAN
                    && !draft.financeKind().printsLoan()) {
                throw FederationRefusal.LENDING_LOAN_VALUES_OUTSIDE.raise(RefusalDetail.text(placeholder.label()));
            }
            String format = written.format();
            if (format != null) requirePrintable(placeholder, format);
        }
        if (draft.legal()) requireOfficial(used);
    }

    /**
     * Refuses a shared header or footer containing a placeholder its owner does not have or a format that cannot
     * print its value, and refuses it for the templates in use that print it: the values of an appointment
     * where one of them is not meant for appointments, the values of a loan where one of them draws neither rental
     * agreements nor invoices, and the name a member is called by where one of
     * them is legal.
     *
     * @param owner    the station or the association that keeps the variant
     * @param texts    the texts of the variant
     * @param printing the templates in use that print it
     */
    public void requireKnownInEdge(Owner owner, Stream<String> texts, List<DocumentTemplate> printing) {
        var used = wellFormedKeys(expressionsOf("", "", texts));
        if (used.isEmpty()) return;
        var known = byKey(owner);
        for (String key : used) {
            var written = PlaceholderKey.parse(key);
            var placeholder = known.get(written.base());
            if (placeholder == null) {
                throw DocumentRefusal.DOCUMENT_TEMPLATE_PLACEHOLDER_UNKNOWN.raise(RefusalDetail.text(key));
            }
            if (placeholder.eventOnly() && printing.stream().anyMatch(template -> !template.forAppointments())) {
                throw DocumentRefusal.DOCUMENT_TEMPLATE_APPOINTMENT_VALUES_OUTSIDE.raise(
                        RefusalDetail.text(placeholder.label()));
            }
            if (placeholder.category() == PlaceholderCategory.LOAN
                    && printing.stream()
                            .anyMatch(template -> !template.financeKind().printsLoan())) {
                throw FederationRefusal.LENDING_LOAN_VALUES_OUTSIDE.raise(RefusalDetail.text(placeholder.label()));
            }
            String format = written.format();
            if (format != null) requirePrintable(placeholder, format);
        }
        if (printing.stream().anyMatch(DocumentTemplate::legal)) requireOfficial(used);
    }

    private static void requirePrintable(Placeholder placeholder, String format) {
        var kind = placeholder.dateKind();
        if (kind == null) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_FORMAT_NOT_A_DATE.raise(RefusalDetail.text(placeholder.label()));
        }
        if (DateFormat.of(format).filter(kind::takes).isEmpty()) {
            throw DocumentRefusal.DOCUMENT_TEMPLATE_DATE_FORMAT_INVALID.raise(RefusalDetail.text(format));
        }
    }

    /**
     * The words a placeholder is shown by where it has no value, such as in the list of missing values
     * or a preview without a member: the label of its value, whatever format it prints in.
     *
     * @param known the placeholders of the owner by key
     * @param key   a key as a template writes it
     * @return the label, or the key itself where the owner has no such placeholder
     */
    public static String labelOf(Map<String, Placeholder> known, String key) {
        var placeholder = known.get(PlaceholderKey.parse(key).base());
        return placeholder == null ? key : placeholder.label();
    }

    /**
     * The words a placeholder or a function of placeholders is shown by where it has no value: the label of
     * a value, and for a function its name and the labels of its values.
     *
     * @param known      the placeholders of the owner by key
     * @param expression a placeholder as a template writes it
     * @param language   the language the labels are written in
     * @return the words
     */
    public static String labelOf(
            Map<String, Placeholder> known, PlaceholderExpression expression, DocumentLanguage language) {
        return expression.label(key -> labelOf(known, key), language);
    }

    /**
     * Refuses the name a person is called by among the keys of a legal document, whoever the person is.
     *
     * @param keys the keys a legal template names
     */
    public static void requireOfficial(Set<String> keys) {
        boolean called = keys.stream()
                .map(PersonPlaceholder::of)
                .flatMap(Optional::stream)
                .anyMatch(placeholder -> placeholder.field().informal());
        if (called) throw DocumentRefusal.DOCUMENT_TEMPLATE_CALLED_NAME_IN_LEGAL.raise();
    }

    /**
     * Every key a template names in its title, its file name and the texts given.
     *
     * @param titlePattern    the title pattern
     * @param fileNamePattern the file name pattern
     * @param texts           the texts of its content: all of them, or those one member sees
     * @return the keys, in the order they first appear
     */
    public static Set<String> keysOf(String titlePattern, String fileNamePattern, Stream<String> texts) {
        var keys = new LinkedHashSet<String>();
        expressionsOf(titlePattern, fileNamePattern, texts).forEach(expression -> keys.addAll(expression.keys()));
        return keys;
    }

    /**
     * Every placeholder and function of placeholders a template names in its title, its file name and the
     * texts given, each once.
     *
     * @param titlePattern    the title pattern
     * @param fileNamePattern the file name pattern
     * @param texts           the texts of its content: all of them, or those one member sees
     * @return the placeholders by their tokens, in the order they first appear
     */
    public static Collection<PlaceholderExpression> expressionsOf(
            String titlePattern, String fileNamePattern, Stream<String> texts) {
        var byToken = new LinkedHashMap<String, PlaceholderExpression>();
        Stream.concat(Stream.of(titlePattern, fileNamePattern), texts)
                .flatMap(text -> PlaceholderTokens.expressions(text).stream())
                .forEach(expression -> byToken.putIfAbsent(expression.token(), expression));
        return byToken.values();
    }

    /** The keys the placeholders read, refusing a function written wrongly by what was written. */
    private static Set<String> wellFormedKeys(Collection<PlaceholderExpression> expressions) {
        var keys = new LinkedHashSet<String>();
        for (var expression : expressions) {
            if (expression instanceof PlaceholderExpression.Malformed malformed) {
                throw DocumentRefusal.DOCUMENT_TEMPLATE_PLACEHOLDER_UNKNOWN.raise(RefusalDetail.text(malformed.raw()));
            }
            keys.addAll(expression.keys());
        }
        return keys;
    }

    private String languageOf(int stationId) {
        return StationFormat.languageOf(stations.findById(stationId).orElse(null));
    }
}
