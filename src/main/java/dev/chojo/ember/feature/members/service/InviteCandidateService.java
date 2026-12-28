/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.RateLimits;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.members.entity.InviteCandidate;
import dev.chojo.ember.feature.members.repository.InviteCandidateRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Finds the people a member manager may invite into their station by name, so somebody who already has
 * an account on this instance can be asked to join without anybody knowing their address.
 *
 * <p>Who can be found is decided by {@link InviteCandidateRepository}. The search needs one word of a
 * few letters before it answers and returns a handful of names at most, so it narrows down to somebody
 * the manager has in mind rather than listing who is here: single letters such as "a e n" match almost
 * every name and do not count.
 */
@Singleton
public class InviteCandidateService {

    /** The fewest letters the longest word of a search has to carry. */
    public static final int MIN_LETTERS = 3;

    /** The most people one search returns. */
    public static final int MAX_RESULTS = 10;

    /** The most accounts the lookup for a whole list narrows down to before the names are compared. */
    public static final int MAX_LIST_CANDIDATES = 2_000;

    private final InviteCandidateRepository candidates;
    private final InviteCandidateRateLimiter rateLimiter;

    @Inject
    public InviteCandidateService(InviteCandidateRepository candidates, InviteCandidateRateLimiter rateLimiter) {
        this.candidates = candidates;
        this.rateLimiter = rateLimiter;
    }

    /**
     * The people the manager may invite whose name holds every word of the search.
     *
     * @param by     the manager, at the station they invite into
     * @param search what they typed
     * @return at most {@link #MAX_RESULTS} people, by last and first name
     */
    public List<InviteCandidate> search(StationSession by, String search) {
        List<String> words = Arrays.stream(search.trim().split("\\s+"))
                .filter(word -> !word.isBlank())
                .toList();
        if (words.stream().noneMatch(word -> word.length() >= MIN_LETTERS)) {
            throw MemberRefusal.INVITE_SEARCH_TOO_SHORT.raise();
        }
        RateLimits.enforce(MemberRefusal.INVITE_SEARCHING_TOO_OFTEN, rateLimiter.trySearch(by.accountId()));
        return candidates.find(by.accountId(), by.stationId(), words, MAX_RESULTS);
    }

    /**
     * What looking up the names of a list found.
     *
     * @param found      the people each name means, by the name's place in the list, leaving out names that mean
     *                   nobody
     * @param retryAfter the seconds until the manager may search again where they searched too often just now, in
     *                   which case nobody was looked up
     * @param incomplete whether more accounts held a word of the list than one lookup takes, so a name may mean
     *                   somebody who was not found
     */
    public record ListLookup(
            Map<Integer, List<InviteCandidate>> found, Optional<Long> retryAfter, boolean incomplete) {}

    /**
     * The people the manager may invite whose whole name is one of the names of a list, for an import that offers
     * them in place of somebody new.
     *
     * <p>Only the whole name counts, after folding it as {@link MemberNameMatcher} does; a part of a name finds
     * nobody, so a list of name fragments cannot list who has an account here, which the search prevents with its
     * minimum length and its limit. A name needs a word of {@link #MIN_LETTERS} letters to be looked up at all, and
     * the accounts are narrowed down by that word as a whole word of their name. The whole list is one search
     * against the manager's budget. People already at the station or asked already are left out, since the station
     * has them.
     *
     * @param by    the manager, at the station they invite into
     * @param names the names of the list, by their place in it
     * @return what was found
     */
    public ListLookup byWholeName(StationSession by, List<String> names) {
        var words = new LinkedHashSet<String>();
        for (String name : names) {
            MemberNameMatcher.words(name).stream()
                    .max(Comparator.comparingInt(String::length))
                    .filter(word -> word.length() >= MIN_LETTERS)
                    .ifPresent(words::add);
        }
        if (words.isEmpty()) return new ListLookup(Map.of(), Optional.empty(), false);
        var retryAfter = rateLimiter.trySearch(by.accountId());
        if (retryAfter.isPresent()) return new ListLookup(Map.of(), retryAfter, false);

        var held = candidates.findHoldingAnyWord(by.accountId(), by.stationId(), words, MAX_LIST_CANDIDATES + 1);
        boolean incomplete = held.size() > MAX_LIST_CANDIDATES;
        var found = held.stream()
                .limit(MAX_LIST_CANDIDATES)
                .filter(candidate -> !candidate.alreadyHere() && !candidate.alreadyAsked())
                .toList();
        var byAccount = found.stream().collect(Collectors.toMap(InviteCandidate::accountId, candidate -> candidate));
        var matcher = new MemberNameMatcher(found.stream()
                .map(candidate -> new MemberNameMatcher.Candidate(
                        candidate.accountId(), candidate.firstName(), candidate.lastName(), null))
                .toList());

        var meant = new HashMap<Integer, List<InviteCandidate>>();
        for (int i = 0; i < names.size(); i++) {
            var result = matcher.match(names.get(i));
            if (result.level().orElse(null) != MemberNameMatcher.Level.EXACT) continue;
            meant.put(i, result.members().stream().map(byAccount::get).toList());
        }
        return new ListLookup(meant, Optional.empty(), incomplete);
    }

    /**
     * Whether the manager's station may invite this person by name now: they did not decline it lately, and it did
     * not invite them by name within the last day. Counts nothing, unlike {@link #invitable}.
     *
     * @param by        the manager, at the station they invite into
     * @param candidate the person as the manager found them
     * @return {@code true} where an invitation would be taken now
     */
    public boolean mayInviteNow(StationSession by, InviteCandidate candidate) {
        return !candidate.declinedLately() && rateLimiter.mayInvite(by.stationId(), candidate.accountId());
    }

    /**
     * The account behind this uid, checked to be one the manager may invite by name now: one they can
     * find, not at the station already, not waited on, not having declined the station lately, and not
     * invited by name from this station within the last day. Counts the invitation.
     *
     * @param by         the manager, at the station they invite into
     * @param accountUid the account, which the request could name freely
     * @return the account as a candidate
     */
    public InviteCandidate invitable(StationSession by, UUID accountUid) {
        var candidate = checkedInvitable(by, accountUid);
        countInvitation(by, candidate);
        return candidate;
    }

    /**
     * As {@link #invitable}, without counting the invitation, for a caller that checks several before it invites
     * any of them and then counts each with {@link #countInvitation}.
     *
     * @param by         the manager, at the station they invite into
     * @param accountUid the account, which the request could name freely
     * @return the account as a candidate
     */
    public InviteCandidate checkedInvitable(StationSession by, UUID accountUid) {
        var candidate = candidates
                .findReachable(by.accountId(), by.stationId(), accountUid)
                .orElseThrow(MemberRefusal.INVITE_ACCOUNT_NOT_FINDABLE::raise);
        if (candidate.alreadyHere()) throw MemberRefusal.INVITE_ACCOUNT_ALREADY_HERE.raise();
        if (candidate.alreadyAsked()) throw MemberRefusal.INVITE_ACCOUNT_ALREADY_ASKED.raise();
        if (candidate.declinedLately()) throw MemberRefusal.INVITE_ACCOUNT_DECLINED_LATELY.raise();
        RateLimits.enforce(
                MemberRefusal.INVITE_ACCOUNT_INVITED_LATELY,
                rateLimiter.invitationWait(by.stationId(), candidate.accountId()));
        return candidate;
    }

    /**
     * Counts an invitation by name of a checked candidate against the one a day the station may send them.
     *
     * @param by        the manager, at the station they invite into
     * @param candidate the account as {@link #checkedInvitable} returned it
     */
    public void countInvitation(StationSession by, InviteCandidate candidate) {
        RateLimits.enforce(
                MemberRefusal.INVITE_ACCOUNT_INVITED_LATELY,
                rateLimiter.tryInvite(by.stationId(), candidate.accountId()));
    }
}
