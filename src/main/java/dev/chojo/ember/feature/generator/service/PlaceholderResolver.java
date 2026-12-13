/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.cluster.entity.Cluster;
import dev.chojo.ember.feature.cluster.service.ClusterService;
import dev.chojo.ember.feature.generator.entity.BuiltInPlaceholder;
import dev.chojo.ember.feature.generator.entity.DataSubject;
import dev.chojo.ember.feature.generator.entity.DateFormat;
import dev.chojo.ember.feature.generator.entity.DateKind;
import dev.chojo.ember.feature.generator.entity.DocumentIssuer;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.ExemptionStatement;
import dev.chojo.ember.feature.generator.entity.FinanceFacts;
import dev.chojo.ember.feature.generator.entity.GenerationContext;
import dev.chojo.ember.feature.generator.entity.LoanFacts;
import dev.chojo.ember.feature.generator.entity.PersonPlaceholder;
import dev.chojo.ember.feature.generator.entity.PersonRole;
import dev.chojo.ember.feature.generator.entity.PlaceholderContributor;
import dev.chojo.ember.feature.generator.entity.PlaceholderKey;
import dev.chojo.ember.feature.generator.entity.PronounKey;
import dev.chojo.ember.feature.generator.entity.PronounRole;
import dev.chojo.ember.feature.generator.entity.ResolvedValues;
import dev.chojo.ember.feature.generator.entity.SignerCaptions;
import dev.chojo.ember.feature.generator.entity.SubjectRole;
import dev.chojo.ember.feature.members.entity.FieldOrigin;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.entity.OwnedProfileField;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.ProfileFieldValue;
import dev.chojo.ember.feature.members.entity.PronounSet;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.GenderFields;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.members.service.ProfileFieldCore;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.question.QuestionText;
import dev.chojo.ember.feature.question.QuestionValues;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.util.DocumentWord;
import dev.chojo.ember.util.EuroAmounts;
import dev.chojo.ember.util.StoredDay;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Fills the placeholders a template names with what is known about one member, at the moment the
 * document is generated.
 *
 * <p>Names are official names: the register's first name and surname, for the member, the guardians,
 * the issuer and whoever generates the document. The issuer is named only while they are a current
 * member of the station the document is drawn at; otherwise their name is missing. Only {@code member.calledName} reads the name a member is called
 * by, and only an informal template may name it. Profile answers are written the way exports write
 * them ({@link QuestionText#format}), so a date reads as a day and yes as a word of the template's
 * language. The pronouns follow the member's answer to the station's gender field ({@link GenderFields}),
 * in the template's language.
 *
 * <p>A date prints in the format its key names after a bar ({@link PlaceholderKey}, {@link DateFormat}),
 * the names of months and weekdays in the template's language. Without one a day prints as
 * {@code 03.10.2026}, and the start and end of an appointment add the time of day. A format that cannot
 * print the value, which saving a template refuses, leaves it missing.
 *
 * <p>Values are always read at the member's own station, whoever keeps the template: {@code station.*}
 * names that station and {@code association.*} the association it belongs to, so one template of an
 * association names the right station for every member. An answer to a question of the association is
 * read where the question reaches the station; where it does not, the value is missing.
 *
 * <p>The guardians are taken in the order the member page sets: the one marked first is
 * {@code guardian1}. A guardian whose data a template names is one of the people the document is
 * about, and is listed among its data subjects. The values of a second guardian the member does not
 * have are empty and not missing; a member without any guardian misses the first guardian's values.
 */
@Singleton
public class PlaceholderResolver {
    private static final String EXEMPT_DE = """
            Wir sind wegen %s nach %s des Finanzamtes %s, StNr. %s, vom %s für den letzten Veranlagungszeitraum \
            %s nach § 5 Abs. 1 Nr. 9 des Körperschaftsteuergesetzes von der Körperschaftsteuer und nach § 3 Nr. 6 \
            des Gewerbesteuergesetzes von der Gewerbesteuer befreit.""";
    private static final String EXEMPT_EN = """
            For %s we are exempt from corporation tax under § 5 (1) no. 9 of the Corporation Tax Act and from trade \
            tax under § 3 no. 6 of the Trade Tax Act by %s of the tax office %s, tax number %s, of %s for the last \
            assessment period %s.""";
    private static final String FINDING_DE = """
            Die Einhaltung der satzungsmäßigen Voraussetzungen nach den §§ 51, 59, 60 und 61 AO wurde vom Finanzamt \
            %s, StNr. %s, mit Bescheid vom %s nach § 60a AO gesondert festgestellt. Wir fördern nach unserer Satzung \
            %s.""";
    private static final String FINDING_EN = """
            Compliance with the statutory requirements under §§ 51, 59, 60 and 61 of the Fiscal Code was separately \
            found by the tax office %s, tax number %s, by notice of %s under § 60a of the Fiscal Code. Under our \
            statutes we promote %s.""";

    private final StationRepository stations;
    private final StationMemberRepository members;
    private final AccountRepository accounts;
    private final MemberNameResolver names;
    private final ProfileFieldRepository profileFields;
    private final ProfileFieldCore fieldOwners;
    private final GenderFields genders;
    private final ClusterService clusters;
    private final Clock clock;

    @Inject
    public PlaceholderResolver(
            StationRepository stations,
            StationMemberRepository members,
            AccountRepository accounts,
            MemberNameResolver names,
            ProfileFieldRepository profileFields,
            ProfileFieldCore fieldOwners,
            GenderFields genders,
            ClusterService clusters) {
        this(stations, members, accounts, names, profileFields, fieldOwners, genders, clusters, Clock.systemUTC());
    }

    /**
     * @param clock what today is read from, which a test moves
     */
    public PlaceholderResolver(
            StationRepository stations,
            StationMemberRepository members,
            AccountRepository accounts,
            MemberNameResolver names,
            ProfileFieldRepository profileFields,
            ProfileFieldCore fieldOwners,
            GenderFields genders,
            ClusterService clusters,
            Clock clock) {
        this.stations = stations;
        this.members = members;
        this.accounts = accounts;
        this.names = names;
        this.profileFields = profileFields;
        this.fieldOwners = fieldOwners;
        this.genders = genders;
        this.clusters = clusters;
        this.clock = clock;
    }

    /**
     * The values of the given keys for one member.
     *
     * @param stationId the station that files the document
     * @param memberId  the member it is about
     * @param keys      the keys the template names
     * @param language  the language the template writes in, which picks the pronouns and how dates and
     *                  answers are written
     * @param context   who generates it and for which appointment
     * @return the values, the keys without one, and whose data went in
     */
    public ResolvedValues resolve(
            int stationId, int memberId, Set<String> keys, DocumentLanguage language, GenerationContext context) {
        return batch(List.of(memberId)).resolve(stationId, memberId, keys, language, context);
    }

    /**
     * Reads the values of many members, as a run of one template does.
     *
     * @param memberIds the members documents are drawn for
     * @return what reads their values, each piece read once for all of them
     */
    public Batch batch(Collection<Integer> memberIds) {
        return new Batch(Set.copyOf(memberIds));
    }

    /**
     * The values a template can only show by their labels, for a preview without a member.
     *
     * <p>A station's template shows the station's own data and its association's; an association's
     * template shows the association's only, since it is generated at each of its stations.
     *
     * @param owner    the station or the association that keeps the template
     * @param language the language the template writes in
     * @param keys     the keys the template names, a date with the format it names
     * @return today's date and the data of the station and the association, which need no member, by
     *         the keys that name them
     */
    public Map<String, String> withoutMember(Owner owner, DocumentLanguage language, Set<String> keys) {
        var station = owner instanceof Owner.Station own
                ? stations.findById(own.stationId()).orElse(null)
                : null;
        var association =
                switch (owner) {
                    case Owner.Station own -> clusters.findByStation(own.stationId());
                    case Owner.Association own -> clusters.findById(own.clusterId());
                    case Owner.Instance ignored -> Optional.<Cluster>empty();
                };
        var place = new StationFacts(new Place(station, association.orElse(null)));
        var reading = new Reading(batch(List.of()), place, 0, language, GenerationContext.NOBODY);
        var values = new HashMap<String, String>();
        for (String key : keys) {
            boolean needsNoMember = BuiltInPlaceholder.of(key)
                    .filter(BuiltInPlaceholder::needsNoMember)
                    .isPresent();
            if (needsNoMember) reading.value(key).ifPresent(value -> values.put(key, value));
        }
        return values;
    }

    /**
     * The values of a document about nobody in particular, drawn at a station for one date of an appointment:
     * the values of the appointment, today's date and the data of the station and its association. A key that
     * reads a person stays without a value.
     *
     * @param stationId the station the document is drawn at
     * @param keys      the keys the template names, a date with the format it names
     * @param language  the language the template writes in
     * @param event     the appointment on that date
     * @return the values by the keys that name them, and the keys without one
     */
    public ResolvedValues forAppointment(
            int stationId, Set<String> keys, DocumentLanguage language, GenerationContext.EventFacts event) {
        var place = new StationFacts(new Place(
                stations.findById(stationId).orElse(null),
                clusters.findByStation(stationId).orElse(null)));
        var context = new GenerationContext(null, event, DocumentIssuer.NONE);
        var reading = new Reading(batch(List.of()), place, 0, language, context);
        var values = new LinkedHashMap<String, String>();
        var missing = new ArrayList<String>();
        for (String key : keys) {
            boolean aboutNobody = BuiltInPlaceholder.of(key)
                    .filter(BuiltInPlaceholder::needsNoPerson)
                    .isPresent();
            String value = aboutNobody ? reading.value(key).map(String::strip).orElse("") : "";
            if (value.isEmpty()) {
                missing.add(key);
            } else {
                values.put(key, value);
            }
        }
        return new ResolvedValues(values, missing, List.of());
    }

    /**
     * The values of an invoice or a donation receipt a finance template draws, about no member: what the
     * document states, today's date, the data of the station and its association, and the issuer and whoever
     * draws it. An invoice issued for a loan prints the loan's values too ({@link GenerationContext#loan()}); any
     * other invoice prints them empty. A key that reads a member, a guardian or an answer stays without a value.
     *
     * @param stationId the station the document is drawn at
     * @param keys      the keys the template uses, a date with the format written after it
     * @param language  the language the template writes in
     * @param context   who draws it, who issues it and what it states
     * @return the values by the keys that name them, and the keys without one
     */
    public ResolvedValues forFinance(
            int stationId, Set<String> keys, DocumentLanguage language, GenerationContext context) {
        return forFinance(stationId, keys, language, context, PlaceholderContributor.NONE);
    }

    /**
     * The values of an invoice or a donation receipt a finance template draws, as {@link #forFinance(int, Set,
     * DocumentLanguage, GenerationContext)} reads them, with the keys left without a value then asked of the feature
     * that issues the document. A value of a loan the context has no loan for is asked of that feature too, and
     * prints empty where it adds none.
     *
     * @param stationId the station the document is drawn at
     * @param keys      the keys the template uses, a date with the format written after it
     * @param language  the language the template writes in
     * @param context   who draws it, who issues it and what it states
     * @param extra     the values the issuing feature adds
     * @return the values by the keys that name them, and the keys without one
     */
    public ResolvedValues forFinance(
            int stationId,
            Set<String> keys,
            DocumentLanguage language,
            GenerationContext context,
            PlaceholderContributor extra) {
        return aboutNoMember(stationId, keys, language, context, extra);
    }

    /**
     * The values of a rental agreement or another document drawn for a loan, about no member: what it states about
     * the loan ({@link GenerationContext#loan()}), today's date, the data of the station and its association, and
     * the issuer and whoever draws it. A key that reads a member, a guardian, an answer or a finance document stays
     * without a value.
     *
     * @param stationId the station that lends
     * @param keys      the keys the template uses, a date with the format written after it
     * @param language  the language the template writes in
     * @param context   who draws it, who issues it and the loan
     * @return the values by the keys that name them, and the keys without one
     */
    public ResolvedValues forLoan(
            int stationId, Set<String> keys, DocumentLanguage language, GenerationContext context) {
        return aboutNoMember(stationId, keys, language, context, PlaceholderContributor.NONE);
    }

    private ResolvedValues aboutNoMember(
            int stationId,
            Set<String> keys,
            DocumentLanguage language,
            GenerationContext context,
            PlaceholderContributor extra) {
        var place = new StationFacts(new Place(
                stations.findById(stationId).orElse(null),
                clusters.findByStation(stationId).orElse(null)));
        var reading = new Reading(batch(List.of()), place, 0, language, context);
        var values = new LinkedHashMap<String, String>();
        var missing = new ArrayList<String>();
        for (String key : keys) {
            if (BuiltInPlaceholder.of(key).filter(BuiltInPlaceholder::loanOnly).isPresent() && context.loan() == null) {
                values.put(key, extra.value(key, language).map(String::strip).orElse(""));
                continue;
            }
            var read = aboutNoMember(key) ? reading.value(key).map(String::strip) : Optional.<String>empty();
            if (read.filter(value -> !value.isEmpty() || emptyIsAValue(key)).isPresent()) {
                values.put(key, read.get());
                continue;
            }
            var added = extra.value(key, language).map(String::strip).filter(value -> !value.isEmpty());
            if (added.isPresent()) {
                values.put(key, added.get());
            } else {
                missing.add(key);
            }
        }
        return new ResolvedValues(values, missing, List.of());
    }

    /**
     * Where values are read. It reaches {@link StationFacts} as one record because the null check
     * misplaces a nullable parameter on the constructor of an inner class.
     *
     * @param station     the station that files the document, or null where it is gone or not known yet
     * @param association the association of that station, or null where it belongs to none
     */
    private record Place(
            @Nullable Station station, @Nullable Cluster association) {}

    /**
     * Reads the values of many members, as a run of one template does. What is the same for every member
     * of a station is read once: the station, its association, the questions asked there and the
     * association's address. What each member needs is read for all of the members at once, the first
     * time one of them needs it: their memberships, their guardians and their answers to the station's and
     * the association's questions. Whoever else a document names, a guardian or the issuer, is read once
     * however many documents name them.
     *
     * <p>It is meant for one run and one thread, and it reads what is there when a piece is first needed:
     * an answer given after that reaches the next run.
     */
    public final class Batch {
        private final Set<Integer> memberIds;
        private final Map<Integer, Optional<StationMember>> memberships = new HashMap<>();
        private final Map<Integer, List<StationMember>> guardians = new HashMap<>();
        private final Map<FieldOrigin, Map<Integer, List<ProfileFieldValue>>> answers =
                new EnumMap<>(FieldOrigin.class);
        private final Map<Integer, StationFacts> places = new HashMap<>();
        private final Map<Integer, Optional<String>> emails = new HashMap<>();
        private boolean membershipsRead;
        private boolean guardiansRead;

        private Batch(Set<Integer> memberIds) {
            this.memberIds = memberIds;
        }

        /**
         * @param memberId a member
         * @return the station the member belongs to, where every document about them is drawn and filed,
         *         or empty where there is no such member
         */
        public Optional<Integer> stationOf(int memberId) {
            return membership(memberId).map(StationMember::stationId);
        }

        /**
         * @param memberId a member
         * @return how many guardians the member has
         */
        public int guardians(int memberId) {
            return guardiansOf(memberId).size();
        }

        /**
         * The names printed under the signature fields of a member's document: the member's, their
         * guardians' in their set order and the issuer's, each the official name.
         *
         * @param memberId a member
         * @param language the language the document is written in
         * @param issuer   the issuer's name as the document prints it, or null where it names none
         * @return the captions
         */
        public SignerCaptions captions(int memberId, DocumentLanguage language, @Nullable String issuer) {
            var guardianNames = guardiansOf(memberId).stream()
                    .map(guardian -> names.official(guardian.id()))
                    .toList();
            return new SignerCaptions(language, names.official(memberId), guardianNames, issuer);
        }

        /**
         * @param stationId a station
         * @return the station, or null where it is gone
         */
        public @Nullable Station station(int stationId) {
            return facts(stationId).station;
        }

        /**
         * The values of the given keys for one member, as {@link PlaceholderResolver#resolve} reads them.
         *
         * @param stationId the station that files the document
         * @param memberId  the member it is about
         * @param keys      the keys the template names
         * @param language  the language the template writes in
         * @param context   who generates it and for which appointment
         * @return the values, the keys without one, and whose data went in
         */
        public ResolvedValues resolve(
                int stationId, int memberId, Set<String> keys, DocumentLanguage language, GenerationContext context) {
            var reading = new Reading(this, facts(stationId), memberId, language, context);
            var values = new LinkedHashMap<String, String>();
            var missing = new ArrayList<String>();
            for (String key : keys) {
                if (reading.ofAbsentSecondGuardian(key)) {
                    values.put(key, "");
                    continue;
                }
                var read = reading.value(key).map(String::strip);
                if (read.filter(value -> !value.isEmpty() || emptyIsAValue(key)).isPresent()) {
                    values.put(key, read.get());
                } else {
                    missing.add(key);
                }
            }
            return new ResolvedValues(values, missing, reading.subjects(keys));
        }

        private StationFacts facts(int stationId) {
            return places.computeIfAbsent(
                    stationId,
                    id -> new StationFacts(new Place(
                            stations.findById(id).orElse(null),
                            clusters.findByStation(id).orElse(null))));
        }

        private Optional<StationMember> membership(int id) {
            if (!membershipsRead && memberIds.contains(id)) {
                membershipsRead = true;
                memberIds.forEach(member -> memberships.put(member, Optional.empty()));
                members.findByIds(List.copyOf(memberIds))
                        .forEach(member -> memberships.put(member.id(), Optional.of(member)));
            }
            return memberships.computeIfAbsent(id, members::findById);
        }

        /**
         * The mail address of a member's account, where mail can reach it; all members' accounts are read at
         * once the first time one of them is needed.
         */
        private Optional<String> emailOf(int memberId) {
            if (!emails.containsKey(memberId) && memberIds.contains(memberId)) {
                var accountIds = new HashMap<Integer, Integer>();
                memberIds.forEach(member -> membership(member)
                        .map(StationMember::accountId)
                        .ifPresent(accountId -> accountIds.put(accountId, member)));
                memberIds.forEach(member -> emails.put(member, Optional.empty()));
                accounts.findByIds(accountIds.keySet()).stream()
                        .filter(Account::hasRealEmail)
                        .forEach(account -> emails.put(accountIds.get(account.id()), Optional.of(account.email())));
            }
            return emails.computeIfAbsent(memberId, id -> membership(id)
                    .map(StationMember::accountId)
                    .flatMap(accounts::findById)
                    .filter(Account::hasRealEmail)
                    .map(Account::email));
        }

        private List<StationMember> guardiansOf(int memberId) {
            if (!guardiansRead && memberIds.contains(memberId)) {
                guardiansRead = true;
                var found = members.findManagersOf(memberIds);
                memberIds.forEach(member -> guardians.put(member, found.getOrDefault(member, List.of())));
            }
            return guardians.computeIfAbsent(memberId, members::findManagers);
        }

        /** Every answer one person gave to the questions of the station or of the association. */
        private List<ProfileFieldValue> answersOf(FieldOrigin origin, int whose) {
            var owner = fieldOwners.owner(origin);
            var read = answers.computeIfAbsent(origin, ignored -> new HashMap<>());
            if (!read.containsKey(whose) && memberIds.contains(whose)) {
                var all = new HashMap<Integer, List<ProfileFieldValue>>();
                memberIds.forEach(member -> all.put(member, new ArrayList<>()));
                owner.answersOf(memberIds)
                        .forEach(answer -> all.computeIfAbsent(answer.memberId(), ignored -> new ArrayList<>())
                                .add(answer));
                all.forEach(read::putIfAbsent);
            }
            return read.computeIfAbsent(whose, owner::answersOf);
        }
    }

    /**
     * What is the same for every member of one station, each piece read the first time it is needed.
     */
    private final class StationFacts {
        private final @Nullable Station station;
        private final @Nullable Cluster association;
        private final Map<Integer, Optional<ProfileField>> fields = new HashMap<>();
        private final Map<Integer, Optional<OwnedProfileField>> associationFields = new HashMap<>();
        private @Nullable Optional<ProfileField> birthDateField;
        private @Nullable Optional<OwnedProfileField> genderField;
        private @Nullable Optional<String> associationAddress;

        StationFacts(Place place) {
            this.station = place.station();
            this.association = place.association();
        }

        int stationId() {
            return station == null ? 0 : station.id();
        }

        Optional<ProfileField> field(int fieldId) {
            return fields.computeIfAbsent(fieldId, id -> profileFields
                    .findById(id)
                    .filter(field -> field.stationId() == stationId())
                    .filter(field -> field.fieldType().holdsValue()));
        }

        Optional<OwnedProfileField> associationField(int fieldId) {
            return associationFields.computeIfAbsent(fieldId, id -> fieldOwners
                    .owner(FieldOrigin.CLUSTER)
                    .askedAt(stationId(), id)
                    .filter(field -> field.type().holdsValue()));
        }

        Optional<ProfileField> birthDateField() {
            if (birthDateField == null) {
                birthDateField = profileFields.findAllByStationAndType(stationId(), FieldType.BIRTH_DATE).stream()
                        .findFirst();
            }
            return birthDateField;
        }

        Optional<OwnedProfileField> genderField() {
            if (genderField == null) genderField = genders.askedAt(stationId());
            return genderField;
        }

        /**
         * Where the association is, which is where its home station is: the street, then the postal code
         * and the town, on one line.
         */
        @Nullable
        String associationAddress() {
            if (associationAddress == null) associationAddress = Optional.ofNullable(readAssociationAddress());
            return associationAddress.orElse(null);
        }

        private @Nullable String readAssociationAddress() {
            if (association == null) return null;
            return stations.findById(association.homeStationId())
                    .map(home -> Stream.of(
                                    home.addressLine(),
                                    Stream.of(home.postalCode(), home.city())
                                            .filter(part -> part != null && !part.isBlank())
                                            .collect(Collectors.joining(" ")))
                            .filter(part -> part != null && !part.isBlank())
                            .collect(Collectors.joining(", ")))
                    .orElse(null);
        }
    }

    /**
     * Everything read for one member while their values are filled in, each piece read once.
     */
    private final class Reading {
        private final Batch batch;
        private final StationFacts place;
        private final @Nullable Station station;
        private final @Nullable Cluster association;
        private final int memberId;
        private final GenerationContext context;
        private final DocumentLanguage documentLanguage;
        private final String language;
        private final ZoneId zone;

        Reading(Batch batch, StationFacts place, int memberId, DocumentLanguage language, GenerationContext context) {
            this.batch = batch;
            this.place = place;
            this.station = place.station;
            this.association = place.association;
            this.memberId = memberId;
            this.context = context;
            this.documentLanguage = language;
            this.language = documentLanguage.code();
            this.zone = StationFormat.timezoneOf(station);
        }

        Optional<String> value(String written) {
            var key = PlaceholderKey.parse(written);
            String format = key.format();
            if (format != null) {
                return DateFormat.of(format)
                        .flatMap(printed -> dated(key.base()).flatMap(date -> printed.format(date, documentLanguage)));
            }
            var builtIn = BuiltInPlaceholder.of(key.base());
            if (builtIn.isPresent()) return Optional.ofNullable(builtIn(builtIn.get()));
            var person = PersonPlaceholder.of(key.base());
            if (person.isPresent()) return personValue(person.get());
            var pronoun = PronounKey.parse(key.base());
            if (pronoun.isPresent()) return pronoun(pronoun.get());
            return answerOf(key.base()).map(this::written);
        }

        /**
         * The date a key reads, a day or a day with a time of day in the station's time zone: a date of the
         * member, today, the start or end of the appointment, or an answer to a profile question of a date
         * type.
         */
        private Optional<TemporalAccessor> dated(String key) {
            var builtIn = BuiltInPlaceholder.of(key);
            if (builtIn.isPresent()) return dated(builtIn.get());
            var person = PersonPlaceholder.of(key);
            if (person.isPresent()) return personDated(person.get());
            return answerOf(key)
                    .filter(answer -> DateKind.of(answer.type()) != null)
                    .flatMap(answer -> StoredDay.of(QuestionValues.read(answer.stored())));
        }

        private Optional<TemporalAccessor> dated(BuiltInPlaceholder placeholder) {
            var event = Optional.ofNullable(context.event());
            return switch (placeholder) {
                case TODAY -> Optional.of(today());
                case EVENT_START -> event.map(facts -> facts.start().atZone(zone));
                case EVENT_END -> event.map(facts -> facts.end().atZone(zone));
                case FINANCE_DATE -> finance().map(FinanceFacts::issuedOn);
                case FINANCE_DUE_DATE -> finance().map(FinanceFacts::dueDate);
                case FINANCE_DONATION_DATE ->
                    finance()
                            .flatMap(facts ->
                                    facts.donations().stream().findFirst().map(FinanceFacts.Donation::day));
                case FINANCE_EXEMPTION_DATE ->
                    finance().map(facts -> facts.holder().exemptionNoticeDate());
                case LOAN_DATE_FROM -> loan().map(LoanFacts::dateFrom);
                case LOAN_DATE_TO -> loan().map(LoanFacts::dateTo);
                default -> Optional.empty();
            };
        }

        /** A date of a built-in placeholder in the format its kind prints in where the key names none. */
        private @Nullable String standard(BuiltInPlaceholder placeholder) {
            var kind = Objects.requireNonNull(placeholder.dateKind(), "only a date is printed as one");
            return dated(placeholder)
                    .flatMap(date -> DateFormat.of(kind.standard()).format(date, documentLanguage))
                    .orElse(null);
        }

        /**
         * The answer a key reads: the member's or a guardian's to a question of the station or the
         * association, empty where the guardian, the question or the answer is not there.
         */
        private Optional<Answer> answerOf(String key) {
            int whose = memberId;
            String asked = key;
            for (int index = 0; index < PlaceholderCatalogue.GUARDIANS.size(); index++) {
                String prefix = PlaceholderCatalogue.GUARDIANS.get(index);
                if (!key.startsWith(prefix)) continue;
                var guardian = guardian(index);
                if (guardian.isEmpty()) return Optional.empty();
                whose = guardian.get().id();
                asked = key.substring(prefix.length());
                break;
            }
            if (asked.startsWith(PlaceholderCatalogue.PROFILE)) {
                return answer(whose, asked.substring(PlaceholderCatalogue.PROFILE.length()));
            }
            if (asked.startsWith(PlaceholderCatalogue.ASSOCIATION_PROFILE)) {
                return associationAnswer(whose, asked.substring(PlaceholderCatalogue.ASSOCIATION_PROFILE.length()));
            }
            return Optional.empty();
        }

        private @Nullable String builtIn(BuiltInPlaceholder placeholder) {
            return switch (placeholder) {
                case EVENT_START,
                        EVENT_END,
                        TODAY,
                        FINANCE_DATE,
                        FINANCE_DUE_DATE,
                        FINANCE_DONATION_DATE,
                        FINANCE_EXEMPTION_DATE,
                        LOAN_DATE_FROM,
                        LOAN_DATE_TO -> standard(placeholder);
                case LOAN_BORROWER_NAME,
                        LOAN_BILLING_ADDRESS,
                        LOAN_PHONE,
                        LOAN_PERIOD,
                        LOAN_OCCASION,
                        LOAN_LINES,
                        LOAN_PIECES,
                        LOAN_DEPOSIT ->
                    loan().map(facts -> loanText(placeholder, facts)).orElse(null);
                case LOAN_LENDER -> loan().map(facts -> lender()).orElse(null);
                case FINANCE_NUMBER,
                        FINANCE_AMOUNT,
                        FINANCE_AMOUNT_IN_WORDS,
                        FINANCE_PURPOSE,
                        FINANCE_RECIPIENT_NAME,
                        FINANCE_RECIPIENT_ADDRESS,
                        FINANCE_DONATIONS,
                        FINANCE_YEAR,
                        FINANCE_RECEIPT_KIND,
                        FINANCE_HOLDER_NAME,
                        FINANCE_HOLDER_ADDRESS,
                        FINANCE_TAX_NUMBER,
                        FINANCE_TAX_OFFICE,
                        FINANCE_EXEMPTION_PERIOD,
                        FINANCE_EXEMPTION_STATEMENT,
                        FINANCE_EXEMPT_PURPOSES,
                        FINANCE_SIGNATORY,
                        FINANCE_VAT_NOTE,
                        FINANCE_IBAN,
                        FINANCE_BANK_NAME ->
                    finance().map(facts -> financeText(placeholder, facts)).orElse(null);
                case FINANCE_NET_AMOUNT, FINANCE_VAT_AMOUNTS, FINANCE_GROSS_AMOUNT, FINANCE_POSITIONS ->
                    finance()
                            .map(facts -> invoiceText(placeholder, facts.invoice()))
                            .orElse(null);
                case STATION_NAME -> station == null ? null : station.name();
                case STATION_ADDRESS -> station == null ? null : station.addressLine();
                case STATION_POSTAL_CODE -> station == null ? null : station.postalCode();
                case STATION_CITY -> station == null ? null : station.city();
                case ASSOCIATION_NAME -> association == null ? null : association.name();
                case ASSOCIATION_ADDRESS -> place.associationAddress();
                case EVENT_NAME -> event(GenerationContext.EventFacts::name);
                case EVENT_LOCATION -> event(GenerationContext.EventFacts::location);
                case EVENT_MEETING_POINT -> event(GenerationContext.EventFacts::meetingPoint);
                case ISSUER_FUNCTION -> context.issuer().function();
            };
        }

        private Optional<FinanceFacts> finance() {
            return Optional.ofNullable(context.finance());
        }

        private Optional<LoanFacts> loan() {
            return Optional.ofNullable(context.loan());
        }

        /**
         * A value of a loan that is no date: the period as its first and last day joined in the template's language,
         * the lines as one line each with how many, such as {@code 2 × Bierbank}, and the pieces as one line each
         * with their identifier where they have one.
         */
        private @Nullable String loanText(BuiltInPlaceholder placeholder, LoanFacts facts) {
            return switch (placeholder) {
                case LOAN_BORROWER_NAME -> facts.borrowerName();
                case LOAN_BILLING_ADDRESS -> facts.billingAddress();
                case LOAN_PHONE -> Objects.requireNonNullElse(facts.phone(), "");
                case LOAN_PERIOD -> period(facts);
                case LOAN_OCCASION -> facts.occasion();
                case LOAN_LINES ->
                    facts.lines().stream()
                            .map(line -> line.quantity() + " × " + line.name())
                            .collect(Collectors.joining("\n"));
                case LOAN_PIECES ->
                    facts.pieces().stream()
                            .map(piece -> {
                                String internalId = piece.internalId();
                                return internalId == null || internalId.isBlank()
                                        ? piece.name()
                                        : piece.name() + " (" + internalId + ")";
                            })
                            .collect(Collectors.joining("\n"));
                case LOAN_DEPOSIT -> {
                    Integer deposit = facts.depositCents();
                    yield deposit == null ? "" : EuroAmounts.figures(deposit, documentLanguage);
                }
                default -> null;
            };
        }

        private @Nullable String period(LoanFacts facts) {
            var format = DateFormat.of(DateKind.DATE.standard());
            var from = format.format(facts.dateFrom(), documentLanguage);
            var to = format.format(facts.dateTo(), documentLanguage);
            if (from.isEmpty() || to.isEmpty()) return null;
            return range(from.get(), to.get());
        }

        /**
         * A first and a last value joined in the template's language, such as {@code 2022 bis 2024}; the one value
         * alone where both are the same.
         */
        private String range(String from, String to) {
            if (from.equals(to)) return from;
            return from + (documentLanguage == DocumentLanguage.DE ? " bis " : " to ") + to;
        }

        /**
         * The organisation that lends, as a block of lines for the head of a rental agreement: its name, its street,
         * and its postal code with its town, each line left out where it is not set.
         */
        private @Nullable String lender() {
            if (station == null) return null;
            return Stream.of(
                            station.name(),
                            station.addressLine(),
                            Stream.of(station.postalCode(), station.city())
                                    .filter(part -> part != null && !part.isBlank())
                                    .collect(Collectors.joining(" ")))
                    .filter(part -> part != null && !part.isBlank())
                    .collect(Collectors.joining("\n"));
        }

        /** A value of a finance document that is no date, empty text counting as none. */
        private @Nullable String financeText(BuiltInPlaceholder placeholder, FinanceFacts facts) {
            var holder = facts.holder();
            String text =
                    switch (placeholder) {
                        case FINANCE_NUMBER -> facts.number();
                        case FINANCE_AMOUNT -> EuroAmounts.figures(facts.amountCents(), documentLanguage);
                        case FINANCE_AMOUNT_IN_WORDS -> EuroAmounts.words(facts.amountCents(), documentLanguage);
                        case FINANCE_PURPOSE -> facts.purpose();
                        case FINANCE_RECIPIENT_NAME -> facts.recipientName();
                        case FINANCE_RECIPIENT_ADDRESS -> facts.recipientAddress();
                        case FINANCE_DONATIONS -> donationList(facts);
                        case FINANCE_YEAR -> facts.year() == null ? null : String.valueOf(facts.year());
                        case FINANCE_RECEIPT_KIND -> receiptKind(facts);
                        case FINANCE_HOLDER_NAME -> holder.name();
                        case FINANCE_HOLDER_ADDRESS -> holder.address();
                        case FINANCE_TAX_NUMBER -> holder.taxNumber();
                        case FINANCE_TAX_OFFICE -> holder.taxOffice();
                        case FINANCE_EXEMPTION_PERIOD -> exemptionPeriod(holder);
                        case FINANCE_EXEMPTION_STATEMENT -> exemptionStatement(holder);
                        case FINANCE_EXEMPT_PURPOSES -> holder.exemptPurposes();
                        case FINANCE_SIGNATORY -> holder.signatory();
                        case FINANCE_VAT_NOTE -> holder.vatNote();
                        case FINANCE_IBAN -> facts.iban();
                        case FINANCE_BANK_NAME -> facts.bankName();
                        default -> null;
                    };
            return text == null || text.isBlank() ? null : text;
        }

        /**
         * A value an invoice's positions give: its net total, its VAT per rate, its gross total, or its positions as
         * plain text; nothing for a receipt.
         */
        private @Nullable String invoiceText(BuiltInPlaceholder placeholder, FinanceFacts.@Nullable Invoice invoice) {
            if (invoice == null) return null;
            return switch (placeholder) {
                case FINANCE_NET_AMOUNT -> EuroAmounts.figures(invoice.netCents(), documentLanguage);
                case FINANCE_GROSS_AMOUNT -> EuroAmounts.figures(invoice.grossCents(), documentLanguage);
                case FINANCE_VAT_AMOUNTS -> vatList(invoice);
                case FINANCE_POSITIONS -> positionList(invoice);
                default -> null;
            };
        }

        /**
         * The VAT of an invoice, one line per rate above zero with the net amount it is due on, such as
         * {@code 19 % USt. auf 100,00 €: 19,00 €}; empty, though not missing, where no position carries VAT.
         */
        private String vatList(FinanceFacts.Invoice invoice) {
            boolean german = documentLanguage == DocumentLanguage.DE;
            var lines = invoice.vat().stream()
                    .filter(share -> share.rate() > 0)
                    .map(share -> share.rate() + (german ? " % USt. auf " : " % VAT on ")
                            + EuroAmounts.figures(share.netCents(), documentLanguage) + ": "
                            + EuroAmounts.figures(share.vatCents(), documentLanguage))
                    .toList();
            return String.join("\n", lines);
        }

        /**
         * The positions of an invoice as plain text for a template that has no table for them, one line each: its
         * number, text, quantity and unit, unit price, VAT rate and net amount.
         */
        private String positionList(FinanceFacts.Invoice invoice) {
            var positions = invoice.positions();
            return IntStream.range(0, positions.size())
                    .mapToObj(index -> positionLine(index + 1, positions.get(index)))
                    .collect(Collectors.joining("\n"));
        }

        private String positionLine(int number, FinanceFacts.Position position) {
            String unit = position.unit() == null ? "" : " " + position.unit();
            return number + ". " + position.text()
                    + "  " + PositionTable.quantity(position.quantity(), documentLanguage) + unit
                    + " × " + EuroAmounts.figures(position.unitPriceCents(), documentLanguage)
                    + "  " + position.vatRate() + " %"
                    + "  " + EuroAmounts.figures(position.netCents(), documentLanguage);
        }

        /**
         * The assessment period an exemption notice covers: one year where it starts and ends in the same, else the
         * first and the last year joined in the template's language, such as {@code 2022 bis 2024}.
         */
        private @Nullable String exemptionPeriod(FinanceFacts.Issuer holder) {
            Integer from = holder.exemptionPeriodFrom();
            Integer to = holder.exemptionPeriodTo();
            if (from == null || to == null) return null;
            return range(String.valueOf(from), String.valueOf(to));
        }

        /**
         * The sentence of the official receipt form on what the holder's tax privilege rests on, worded for the kind
         * of its notice: a Freistellungsbescheid or the annex to a corporation tax assessment with the last assessment
         * period, or a finding under § 60a AO with the purposes the statutes name. Missing where a value the sentence
         * prints is missing.
         */
        private @Nullable String exemptionStatement(FinanceFacts.Issuer holder) {
            var kind = holder.exemptionStatement();
            String office = holder.taxOffice();
            String number = holder.taxNumber();
            String purposes = holder.exemptPurposes();
            String date = standard(BuiltInPlaceholder.FINANCE_EXEMPTION_DATE);
            if (kind == null || blank(office) || blank(number) || blank(purposes) || date == null) return null;
            boolean german = documentLanguage == DocumentLanguage.DE;
            if (kind == ExemptionStatement.SEPARATE_FINDING) {
                return (german ? FINDING_DE : FINDING_EN).formatted(office, number, date, purposes);
            }
            String period = exemptionPeriod(holder);
            if (period == null) return null;
            boolean annex = kind == ExemptionStatement.TAX_ASSESSMENT_ANNEX;
            String notice = german
                    ? annex ? "der Anlage zum Körperschaftsteuerbescheid" : "dem Freistellungsbescheid"
                    : annex ? "the annex to the corporation tax assessment" : "the exemption notice";
            return (german ? EXEMPT_DE : EXEMPT_EN).formatted(purposes, notice, office, number, date, period);
        }

        private static boolean blank(@Nullable String text) {
            return text == null || text.isBlank();
        }

        /**
         * The donations of a receipt, one line each: the day, the kind and the amount, and whom the money was given
         * for where that is not the receipt's donor.
         */
        private String donationList(FinanceFacts facts) {
            var day = DateFormat.of(DateKind.DATE.standard());
            return facts.donations().stream()
                    .map(donation ->
                            day.format(donation.day(), documentLanguage).orElse("")
                                    + "  " + kindOf(donation)
                                    + "  " + EuroAmounts.figures(donation.amountCents(), documentLanguage)
                                    + givenFor(donation))
                    .collect(Collectors.joining("\n"));
        }

        /** Whom a donation was given for, as the end of its line, empty where it was given for the donor. */
        private String givenFor(FinanceFacts.Donation donation) {
            String name = donation.givenFor();
            if (name == null || name.isBlank()) return "";
            return (documentLanguage == DocumentLanguage.DE ? "  für " : "  for ") + name;
        }

        /**
         * What a receipt confirms, in the official form's words: a gift of money, a membership fee, or both
         * separated by a slash where a collective receipt holds both kinds, the gift of money first.
         */
        private @Nullable String receiptKind(FinanceFacts facts) {
            return facts.donations().stream()
                    .map(FinanceFacts.Donation::membershipFee)
                    .distinct()
                    .sorted()
                    .map(this::kindText)
                    .reduce((first, second) -> first + "/" + second)
                    .orElse(null);
        }

        private String kindOf(FinanceFacts.Donation donation) {
            return kindText(donation.membershipFee());
        }

        /** The kind in the official form's words. */
        private String kindText(boolean membershipFee) {
            boolean german = documentLanguage == DocumentLanguage.DE;
            if (membershipFee) return german ? "Mitgliedsbeitrag" : "Membership fee";
            return german ? "Geldzuwendung" : "Monetary donation";
        }

        /**
         * The official first name, which is the whole name a member who has left still carries.
         */
        private @Nullable String firstName(int id) {
            NameParts parts = names.parts(id);
            String first = parts.firstName();
            return first != null ? first : parts.frozen();
        }

        /**
         * The word for a pronoun, from the person's answer to the station's gender field in the template's
         * language, or the first name where that gives none.
         */
        private Optional<String> pronoun(PronounKey pronoun) {
            return personId(pronoun.person()).flatMap(id -> {
                String first = firstName(id);
                if (first == null) return Optional.empty();
                return Optional.of(Pronouns.of(pronoun, pronounsOf(id).orElse(null), first, documentLanguage));
            });
        }

        private Optional<PronounSet> pronounsOf(int id) {
            return place.genderField()
                    .flatMap(field -> field.config().pronounsOf(gender(id).orElse(null), documentLanguage));
        }

        /** The person's answer to the station's gender field, as the field stores and prints it. */
        private Optional<String> gender(int id) {
            return place.genderField()
                    .flatMap(field -> GenderFields.answerIn(batch.answersOf(field.origin(), id), field));
        }

        private Optional<LocalDate> birthDate(int id) {
            return place.birthDateField()
                    .map(field -> storedAnswer(id, field.id()))
                    .flatMap(StoredDay::of);
        }

        /**
         * The member id of a person a document names: the member, a guardian the member has, the issuer while
         * still a current member of the station, or whoever creates the document; empty where there is none.
         */
        private Optional<Integer> personId(PersonRole role) {
            return switch (role) {
                case MEMBER -> memberId == 0 ? Optional.empty() : Optional.of(memberId);
                case GUARDIAN1 -> guardian(0).map(StationMember::id);
                case GUARDIAN2 -> guardian(1).map(StationMember::id);
                case ISSUER -> issuer();
                case CREATOR -> Optional.ofNullable(context.generatedBy());
            };
        }

        /** One value of one person, the same way for every person. */
        private Optional<String> personValue(PersonPlaceholder placeholder) {
            var kind = placeholder.field().dateKind();
            if (kind != null) {
                return personDated(placeholder)
                        .flatMap(date -> DateFormat.of(kind.standard()).format(date, documentLanguage));
            }
            return personId(placeholder.role())
                    .flatMap(id -> Optional.ofNullable(
                            switch (placeholder.field()) {
                                case FIRST_NAME -> firstName(id);
                                case LAST_NAME -> names.parts(id).lastName();
                                case FULL_NAME -> names.official(id);
                                case CALLED_NAME -> names.called(id);
                                case AGE ->
                                    birthDate(id)
                                            .map(born -> String.valueOf(Period.between(born, today())
                                                    .getYears()))
                                            .orElse(null);
                                case USER_TYPE ->
                                    membership(id)
                                            .map(member -> DocumentWord.forUserType(
                                                    member.userType().name(), language))
                                            .orElse(null);
                                case EMAIL -> batch.emailOf(id).orElse(null);
                                case GENDER -> gender(id).orElse(null);
                                case BIRTH_DATE, JOIN_DATE -> null;
                            }));
        }

        /** A date of one person, the same way for every person. */
        private Optional<TemporalAccessor> personDated(PersonPlaceholder placeholder) {
            return personId(placeholder.role()).flatMap(id -> switch (placeholder.field()) {
                case BIRTH_DATE -> birthDate(id).map(day -> (TemporalAccessor) day);
                case JOIN_DATE -> membership(id).map(StationMember::joinDate).map(day -> (TemporalAccessor) day);
                default -> Optional.<TemporalAccessor>empty();
            });
        }

        private Optional<Answer> answer(int whose, String fieldKey) {
            return fieldIdOf(fieldKey)
                    .flatMap(fieldId -> place.field(fieldId).flatMap(field -> given(FieldOrigin.STATION, whose, fieldId)
                            .map(value -> new Answer(field.fieldType(), value.value()))));
        }

        /**
         * An answer to a question of the association, where the question reaches the station: the
         * association's adapter holds both the question and the answers.
         */
        private Optional<Answer> associationAnswer(int whose, String fieldKey) {
            return fieldIdOf(fieldKey).flatMap(fieldId -> place.associationField(fieldId)
                    .flatMap(field -> given(FieldOrigin.CLUSTER, whose, fieldId)
                            .map(value -> new Answer(field.type(), value.value()))));
        }

        private Optional<ProfileFieldValue> given(FieldOrigin origin, int whose, int fieldId) {
            return batch.answersOf(origin, whose).stream()
                    .filter(value -> value.fieldId() == fieldId)
                    .findFirst();
        }

        /** An answer as exports print it. */
        private String written(Answer answer) {
            return QuestionText.format(
                    answer.type(), answer.stored(), memberNames(answer.type(), answer.stored()), language);
        }

        private static Optional<Integer> fieldIdOf(String fieldKey) {
            try {
                return Optional.of(Integer.parseInt(fieldKey));
            } catch (NumberFormatException notAField) {
                return Optional.empty();
            }
        }

        /** The answer of a question as plain text, as a pronoun mapping or a date reads it. */
        private @Nullable String storedAnswer(int whose, int fieldId) {
            return given(FieldOrigin.STATION, whose, fieldId)
                    .map(value -> QuestionValues.read(value.value()))
                    .orElse(null);
        }

        private Map<Integer, String> memberNames(FieldType type, String stored) {
            if (!type.namesMembers()) return Map.of();
            return QuestionValues.memberIds(QuestionValues.read(stored)).stream()
                    .distinct()
                    .collect(Collectors.toMap(
                            Function.identity(), id -> Objects.requireNonNullElse(names.official(id), "")));
        }

        private Optional<StationMember> membership(int id) {
            return batch.membership(id);
        }

        /**
         * The issuer, where they are still a current member of the station the document is drawn at; one
         * who left or belongs elsewhere issues nothing there.
         */
        private Optional<Integer> issuer() {
            Integer id = context.issuer().memberId();
            if (id == null) return Optional.empty();
            return membership(id)
                    .filter(member -> member.stationId() == stationId() && !member.former())
                    .map(StationMember::id);
        }

        private Optional<StationMember> guardian(int index) {
            var guardians = batch.guardiansOf(memberId);
            return index < guardians.size() ? Optional.of(guardians.get(index)) : Optional.empty();
        }

        /**
         * Whether a key reads the second guardian of a member who has none, which prints empty rather than
         * counting as missing: a member with one guardian is complete.
         */
        boolean ofAbsentSecondGuardian(String key) {
            return key.startsWith(PlaceholderCatalogue.GUARDIANS.get(1))
                    && guardian(1).isEmpty();
        }

        private @Nullable String event(Function<GenerationContext.EventFacts, @Nullable String> read) {
            var event = context.event();
            return event == null ? null : read.apply(event);
        }

        /**
         * The member, and every other person whose value one of the keys reads, each person once.
         */
        List<DataSubject> subjects(Set<String> keys) {
            var subjects = new ArrayList<DataSubject>();
            subjects.add(new DataSubject(memberId, SubjectRole.MEMBER));
            var seen = new HashSet<Integer>(Set.of(memberId));
            for (var role : PersonRole.values()) {
                if (role == PersonRole.MEMBER || keys.stream().noneMatch(key -> readsPerson(key, role))) continue;
                personId(role).filter(seen::add).ifPresent(id -> subjects.add(new DataSubject(id, role.subject())));
            }
            return subjects;
        }

        private int stationId() {
            return place.stationId();
        }

        private LocalDate today() {
            return LocalDate.now(clock.withZone(zone));
        }
    }

    /**
     * Whether a key reads data of a person: any key under the person's prefix but a built-in one, such as the
     * issuer's function, which the template states and nobody's data holds.
     */
    private static boolean readsPerson(String key, PersonRole role) {
        return key.startsWith(role.prefix()) && BuiltInPlaceholder.of(key).isEmpty();
    }

    /**
     * Whether a key reads something known without a member: the station, its association, today, what an
     * invoice or a donation receipt states, the issuer's function, and every value and pronoun of the issuer and
     * of whoever creates the document.
     */
    private static boolean aboutNoMember(String key) {
        boolean builtIn = BuiltInPlaceholder.of(key)
                .filter(placeholder -> placeholder.needsNoMember()
                        || placeholder.financeOnly()
                        || placeholder.loanOnly()
                        || placeholder == BuiltInPlaceholder.ISSUER_FUNCTION)
                .isPresent();
        boolean person = PersonPlaceholder.of(key)
                .filter(placeholder -> !placeholder.role().ofTheMember())
                .isPresent();
        boolean pronoun = PronounKey.parse(PlaceholderKey.parse(key).base())
                .filter(read -> !read.person().ofTheMember())
                .isPresent();
        return builtIn || person || pronoun;
    }

    /**
     * Whether an empty value of a key is a value of its own rather than a missing one: the VAT of an invoice
     * that charges none, and a salutation, which an answer such as divers leaves empty.
     */
    private static boolean emptyIsAValue(String key) {
        return BuiltInPlaceholder.of(key).filter(BuiltInPlaceholder::mayBeEmpty).isPresent()
                || PronounKey.parse(PlaceholderKey.parse(key).base())
                        .filter(read -> read.role() == PronounRole.SALUTATION)
                        .isPresent();
    }

    /**
     * An answer to a profile question as it is stored.
     *
     * @param type   the type of the question
     * @param stored the answer
     */
    private record Answer(FieldType type, String stored) {}
}
