/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.FindableBecause;
import dev.chojo.ember.feature.members.entity.RichMember;
import dev.chojo.ember.feature.members.service.MemberImportService.MemberPreview;
import dev.chojo.ember.feature.members.service.MemberNameMatcher.Candidate;
import dev.chojo.ember.feature.members.service.MemberNameMatcher.Level;
import dev.chojo.ember.feature.question.QuestionValues;
import dev.chojo.ember.util.Json;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * How each row of a member list stands against the people a station already has, and what an import may do with
 * it.
 *
 * <p>Accounts cannot be merged, so a row that may be somebody already here is never turned into a second person
 * without an explicit choice. Every row is matched once for the preview and again, the same way, for the import,
 * which carries the choice made per row; what the import does is what the preview showed.
 *
 * <p>The address decides first: a row whose address belongs to a member here, or to the account a member here waits
 * to be linked with, is that member whatever the name. Otherwise the name is matched over every member of the
 * station, former ones and those still waiting for their account link among them, with {@link MemberNameMatcher}:
 *
 * <ul>
 *   <li>nobody fits: the row is {@link RowState#NEW_ACCOUNT_ASKED} where its address belongs to an account at
 *       another station, whose owner is asked to link it; otherwise {@link RowState#KNOWN} where a person the
 *       importer may invite by name carries its whole name, {@link RowState#KNOWN_NOT_ASKABLE} where every such
 *       person cannot be asked just now, and {@link RowState#NEW} where nobody does,
 *   <li>exactly one member has the whole name: the row is {@link RowState#PRESENT} where neither side holds an
 *       address, {@link RowState#MAYBE_SAME} where either holds one, since then the two differ or one is missing,
 *       and {@link RowState#FORMER} for a former member, who is not brought back by a list,
 *   <li>anything looser, or several members with the whole name: {@link RowState#POSSIBLE}.
 * </ul>
 *
 * <p>A new row is created and one already here is updated by default. A former member is skipped, and a row that
 * may or may not be somebody here or somebody known has no default: the import refuses until it is decided. Two rows on
 * one member, or two new rows of one name and address, lose their default as well, so neither is applied before one
 * of them is changed or struck out.
 */
public final class MemberImportRows {
    private final Map<Integer, RichMember> byId;
    private final Map<UUID, RichMember> byUid;
    private final Map<String, RichMember> byAddress;
    private final Map<Integer, String> pendingAddresses;
    private final Predicate<String> knownAddress;
    private final MemberNameMatcher matcher;
    private final boolean updateOnly;

    /**
     * The rows of one list, matched against one station.
     *
     * @param members          every member of the station, former ones included
     * @param pendingAddresses the address of the account each member still waiting for their link was asked about,
     *                         by member id
     * @param knownAddress     whether an address belongs to any account of this instance
     */
    public MemberImportRows(
            List<RichMember> members, Map<Integer, String> pendingAddresses, Predicate<String> knownAddress) {
        this(members, pendingAddresses, knownAddress, false);
    }

    /**
     * The rows of one list, matched against one station, for an import that may create nobody: it only writes into
     * members found, a row nobody fits is skipped, and since no account is created an address neither raises doubt
     * about a name nor asks anybody.
     *
     * @param members the members the list may write into, former ones included
     * @return the rows' engine
     */
    public static MemberImportRows updatingOnly(List<RichMember> members) {
        return new MemberImportRows(members, Map.of(), _ -> false, true);
    }

    private MemberImportRows(
            List<RichMember> members,
            Map<Integer, String> pendingAddresses,
            Predicate<String> knownAddress,
            boolean updateOnly) {
        this.updateOnly = updateOnly;
        this.pendingAddresses = Map.copyOf(pendingAddresses);
        this.knownAddress = knownAddress;
        this.byId = new HashMap<>();
        this.byUid = new HashMap<>();
        this.byAddress = new HashMap<>();
        for (RichMember member : members) {
            byId.put(member.id(), member);
            byUid.put(member.uid(), member);
            String address = addressOf(member);
            if (address != null) byAddress.putIfAbsent(key(address), member);
        }
        this.matcher = new MemberNameMatcher(members.stream()
                .map(member -> new Candidate(member.id(), member.firstName(), member.lastName(), member.nickname()))
                .toList());
    }

    /** Where a row stands against the people of the station. */
    public enum RowState {
        NEW,
        NEW_ACCOUNT_ASKED,
        KNOWN,
        KNOWN_NOT_ASKABLE,
        PRESENT,
        MAYBE_SAME,
        POSSIBLE,
        FORMER
    }

    /** What the import does with a row. */
    public enum RowAction {
        CREATE,
        UPDATE,
        ASK_KNOWN,
        SKIP
    }

    /**
     * A person outside the station the importer may invite by name, who carries the whole name of a row. Their
     * address is never shown, as in the search.
     *
     * @param accountUid their account
     * @param name       their name
     * @param because    how the importer may find them
     * @param through    the station or association they share with the importer, if that is how
     * @param askable    whether they can be invited now, which they cannot where they declined the station lately or
     *                   were invited by name from it within the last day
     */
    public record KnownPerson(
            UUID accountUid,
            String name,
            FindableBecause because,
            @Nullable String through,
            boolean askable) {}

    /**
     * A member a row may mean, as the preview shows them.
     *
     * @param uid      the member
     * @param name     their name as the station shows it
     * @param email    their address, or null where they have none that mail reaches
     * @param former   whether they have left the station
     * @param joinDate the day they joined, if known
     * @param answers  their current answers to the questions the list fills, as plain text by question id, so the
     *                 preview can show what changes
     */
    public record MatchedMember(
            UUID uid,
            String name,
            @Nullable String email,
            boolean former,
            @Nullable LocalDate joinDate,
            Map<String, String> answers) {}

    /**
     * Where one row stands and what may be done with it.
     *
     * @param state          where the row stands
     * @param action         what the import does with it unless told otherwise, or null where it waits for a choice
     * @param actions        what may be chosen for it
     * @param candidates     the members it may mean, best first
     * @param byAddress      whether its address decided the member, which then is the only one it may update
     * @param sameMemberRows the other rows, by their place in the file, that mean the same member or the same new
     *                       person, which is why this one waits for a choice
     * @param known          the people outside the station who carry the row's whole name, for a row nobody here
     *                       fits
     */
    public record RowMatch(
            RowState state,
            @Nullable RowAction action,
            List<RowAction> actions,
            List<MatchedMember> candidates,
            boolean byAddress,
            List<Integer> sameMemberRows,
            List<KnownPerson> known) {}

    /**
     * What was chosen for one row in the preview.
     *
     * @param row    the row, by its place in the file counted from the first row after the heading
     * @param action what to do with it
     * @param member  the member to update, or null to take the one the row matches
     * @param account the known person to invite, or null to take the one the row matches
     */
    public record RowChoice(
            int row,
            RowAction action,
            @Nullable UUID member,
            @Nullable UUID account) {

        /** A choice that names no known person. */
        public RowChoice(int row, RowAction action, @Nullable UUID member) {
            this(row, action, member, null);
        }
    }

    /**
     * What the import does with one row.
     *
     * @param action  what it does
     * @param member  the member it updates, null unless it updates one
     * @param account the known person it invites, null unless it invites one
     */
    public record Decision(
            RowAction action,
            @Nullable RichMember member,
            @Nullable UUID account) {

        private Decision(RowAction action) {
            this(action, null, null);
        }
    }

    private record Classified(RowState state, List<RichMember> candidates, boolean byAddress, List<KnownPerson> known) {

        private Classified(RowState state, List<RichMember> candidates, boolean byAddress) {
            this(state, candidates, byAddress, List.of());
        }
    }

    /**
     * Matches every row of a list.
     *
     * @param rows      the rows as the mappings read them, each knowing its place in the file
     * @param struckOut the rows struck out, which are matched but take part in no comparison
     * @param fieldIds  the questions the list fills, whose current answers the candidates carry
     * @param known     the people outside the station who carry a row's whole name, by the row's place in the list
     *                  given; empty where people outside are not looked up
     * @return the match of each row, in the order given
     */
    public List<RowMatch> match(
            List<MemberPreview> rows,
            Set<Integer> struckOut,
            Collection<String> fieldIds,
            Map<Integer, List<KnownPerson>> known) {
        var classified = new ArrayList<Classified>();
        for (int i = 0; i < rows.size(); i++) classified.add(classify(rows.get(i), known.getOrDefault(i, List.of())));
        var defaults = new ArrayList<@Nullable RowAction>();
        for (Classified row : classified) defaults.add(defaultAction(row));

        var together = new LinkedHashMap<String, List<Integer>>();
        for (int i = 0; i < rows.size(); i++) {
            if (struckOut.contains(rows.get(i).row())) continue;
            String identity = identity(rows.get(i), classified.get(i), defaults.get(i));
            if (identity != null)
                together.computeIfAbsent(identity, _ -> new ArrayList<>()).add(i);
        }

        var matches = new ArrayList<RowMatch>();
        for (int i = 0; i < rows.size(); i++) {
            Classified row = classified.get(i);
            String identity = identity(rows.get(i), row, defaults.get(i));
            int at = i;
            List<Integer> others =
                    identity == null || struckOut.contains(rows.get(i).row())
                            ? List.of()
                            : together.getOrDefault(identity, List.of()).stream()
                                    .filter(other -> other != at)
                                    .map(other -> rows.get(other).row())
                                    .toList();
            matches.add(new RowMatch(
                    row.state(),
                    others.isEmpty() ? defaults.get(i) : null,
                    actionsFor(row),
                    row.candidates().stream()
                            .map(member -> shown(member, fieldIds))
                            .toList(),
                    row.byAddress(),
                    others,
                    row.known()));
        }
        return matches;
    }

    /**
     * Decides every row for the import, from its match and the choice sent for it.
     *
     * @param rows      the rows as the mappings read them, each knowing its place in the file
     * @param matches   the match of each row, from {@link #match}
     * @param struckOut the rows struck out, which are skipped
     * @param choices   the choices made in the preview; a row without one takes its default
     * @return what to do with each row, in the order given
     * @throws dev.chojo.ember.api.refusal.RefusalResponse {@link MemberRefusal#IMPORT_ROW_UNDECIDED} for a row that
     *     waits for a choice and got none, {@link MemberRefusal#IMPORT_ROW_CHOICE_NOT_TAKEN} for a choice the row does
     *     not take, a member who is not one the row may mean or a known person who is not one it may invite, and
     *     {@link MemberRefusal#IMPORT_ROWS_ON_ONE_MEMBER} where two rows update the same member or invite the same
     *     person; each with the row's line in the file
     */
    public List<Decision> decide(
            List<MemberPreview> rows, List<RowMatch> matches, Set<Integer> struckOut, List<RowChoice> choices) {
        var chosen = new HashMap<Integer, RowChoice>();
        for (RowChoice choice : choices) {
            if (chosen.putIfAbsent(choice.row(), choice) != null) {
                throw MemberRefusal.IMPORT_ROW_CHOICE_NOT_TAKEN.raise(line(choice.row()));
            }
        }
        var decisions = new ArrayList<Decision>();
        var updated = new HashMap<Integer, Integer>();
        var invited = new HashMap<UUID, Integer>();
        for (int i = 0; i < rows.size(); i++) {
            int row = rows.get(i).row();
            if (struckOut.contains(row)) {
                decisions.add(new Decision(RowAction.SKIP));
                continue;
            }
            Decision decision = decide(row, matches.get(i), chosen.get(row));
            RichMember member = decision.member();
            if (member != null && updated.putIfAbsent(member.id(), row) != null) {
                throw MemberRefusal.IMPORT_ROWS_ON_ONE_MEMBER.raise(line(row));
            }
            UUID account = decision.account();
            if (account != null && invited.putIfAbsent(account, row) != null) {
                throw MemberRefusal.IMPORT_ROWS_ON_ONE_MEMBER.raise(line(row));
            }
            decisions.add(decision);
        }
        return decisions;
    }

    /**
     * The member a choice names, or the row's own match where it names none.
     *
     * <p>A row whose address decided the member updates that member and no other. Any other row may update any
     * member of the station, since a list may hold somebody under a name the station does not know them by.
     */
    private Decision decide(int row, RowMatch match, @Nullable RowChoice choice) {
        RowAction action = choice != null ? choice.action() : match.action();
        if (action == null) throw MemberRefusal.IMPORT_ROW_UNDECIDED.raise(line(row));
        if (!match.actions().contains(action)) throw MemberRefusal.IMPORT_ROW_CHOICE_NOT_TAKEN.raise(line(row));
        if (action == RowAction.ASK_KNOWN) return new Decision(action, null, knownPerson(row, match, choice));
        if (action != RowAction.UPDATE) return new Decision(action);

        UUID named = choice == null ? null : choice.member();
        RichMember member = named != null ? byUid.get(named) : onlyCandidate(match);
        if (member == null) throw MemberRefusal.IMPORT_ROW_CHOICE_NOT_TAKEN.raise(line(row));
        if (match.byAddress() && !match.candidates().getFirst().uid().equals(member.uid())) {
            throw MemberRefusal.IMPORT_ROW_CHOICE_NOT_TAKEN.raise(line(row));
        }
        return new Decision(RowAction.UPDATE, member, null);
    }

    /** The known person a choice names, or the row's one askable known person where it names none. */
    private static UUID knownPerson(int row, RowMatch match, @Nullable RowChoice choice) {
        UUID named = choice == null ? null : choice.account();
        var askable = match.known().stream().filter(KnownPerson::askable).toList();
        if (named == null) {
            if (askable.size() != 1) throw MemberRefusal.IMPORT_ROW_CHOICE_NOT_TAKEN.raise(line(row));
            return askable.getFirst().accountUid();
        }
        boolean offered =
                askable.stream().anyMatch(person -> person.accountUid().equals(named));
        if (!offered) throw MemberRefusal.IMPORT_ROW_CHOICE_NOT_TAKEN.raise(line(row));
        return named;
    }

    private @Nullable RichMember onlyCandidate(RowMatch match) {
        if (match.candidates().size() != 1) return null;
        return byUid.get(match.candidates().getFirst().uid());
    }

    private Classified classify(MemberPreview row, List<KnownPerson> known) {
        String address = row.email().trim();
        if (!address.isEmpty()) {
            RichMember here = byAddress.get(key(address));
            if (here != null) {
                return new Classified(here.former() ? RowState.FORMER : RowState.PRESENT, List.of(here), true);
            }
        }

        var result = matcher.match(row.firstName() + " " + row.lastName());
        if (result.level().isEmpty()) {
            if (!address.isEmpty() && knownAddress.test(address)) {
                return new Classified(RowState.NEW_ACCOUNT_ASKED, List.of(), false);
            }
            if (known.isEmpty()) return new Classified(RowState.NEW, List.of(), false);
            boolean askable = known.stream().anyMatch(KnownPerson::askable);
            return new Classified(
                    askable ? RowState.KNOWN : RowState.KNOWN_NOT_ASKABLE, List.of(), false, List.copyOf(known));
        }

        List<RichMember> candidates = result.members().stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .toList();
        if (result.level().get() != Level.EXACT || candidates.size() != 1) {
            return new Classified(RowState.POSSIBLE, candidates, false);
        }
        RichMember member = candidates.getFirst();
        if (member.former()) return new Classified(RowState.FORMER, candidates, false);
        boolean anAddress = !updateOnly && (!address.isEmpty() || addressOf(member) != null);
        return new Classified(anAddress ? RowState.MAYBE_SAME : RowState.PRESENT, candidates, false);
    }

    private @Nullable RowAction defaultAction(Classified row) {
        if (updateOnly && (row.state() == RowState.NEW || row.state() == RowState.NEW_ACCOUNT_ASKED)) {
            return RowAction.SKIP;
        }
        return switch (row.state()) {
            case NEW, NEW_ACCOUNT_ASKED -> RowAction.CREATE;
            case PRESENT -> RowAction.UPDATE;
            case FORMER -> RowAction.SKIP;
            case KNOWN, KNOWN_NOT_ASKABLE, MAYBE_SAME, POSSIBLE -> null;
        };
    }

    private List<RowAction> actionsFor(Classified row) {
        var actions = possibleActions(row);
        if (!updateOnly) return actions;
        return actions.stream()
                .filter(action -> action == RowAction.UPDATE || action == RowAction.SKIP)
                .toList();
    }

    private static List<RowAction> possibleActions(Classified row) {
        if (row.byAddress()) return List.of(RowAction.UPDATE, RowAction.SKIP);
        return switch (row.state()) {
            case PRESENT, FORMER -> List.of(RowAction.UPDATE, RowAction.SKIP);
            case NEW, NEW_ACCOUNT_ASKED, KNOWN_NOT_ASKABLE ->
                List.of(RowAction.CREATE, RowAction.UPDATE, RowAction.SKIP);
            case KNOWN -> List.of(RowAction.ASK_KNOWN, RowAction.CREATE, RowAction.UPDATE, RowAction.SKIP);
            case MAYBE_SAME, POSSIBLE -> List.of(RowAction.UPDATE, RowAction.CREATE, RowAction.SKIP);
        };
    }

    /**
     * Who a row means where it means one person by default: the member it updates, or for a new row its name and
     * address, so a list holding the same person twice is caught before either is applied.
     */
    private static @Nullable String identity(MemberPreview row, Classified classified, @Nullable RowAction action) {
        if (action == RowAction.UPDATE)
            return "member:" + classified.candidates().getFirst().id();
        if (action != RowAction.CREATE) return null;
        var words = new ArrayList<>(MemberNameMatcher.words(row.firstName() + " " + row.lastName()));
        words.sort(null);
        return "new:" + String.join(" ", words) + "|" + key(row.email().trim());
    }

    private MatchedMember shown(RichMember member, Collection<String> fieldIds) {
        var answers = new LinkedHashMap<String, String>();
        for (String fieldId : fieldIds) {
            Object stored = member.profileValues().get(fieldId);
            String text = stored == null ? "" : QuestionValues.read(Json.MAPPER.valueToTree(stored));
            if (!text.isEmpty()) answers.put(fieldId, text);
        }
        return new MatchedMember(
                member.uid(), member.name(), addressOf(member), member.former(), member.joinDate(), answers);
    }

    /**
     * The address mail reaches a member at: their account's, or for one still waiting for their link the address of
     * the account they were asked about.
     */
    private @Nullable String addressOf(RichMember member) {
        String own = member.email();
        if (own != null && Account.isRealEmail(own)) return own;
        String pending = pendingAddresses.get(member.id());
        return pending != null && Account.isRealEmail(pending) ? pending : null;
    }

    private static String key(String address) {
        return address.toLowerCase(Locale.ROOT);
    }

    /**
     * The line a row stands on in the file, as a refusal names it.
     *
     * @param row the row, by its place in the file counted from the first row after the heading
     * @return the detail
     */
    static RefusalDetail line(int row) {
        return RefusalDetail.count(row + 2L, RefusalDetail.CountUnit.LINE);
    }
}
