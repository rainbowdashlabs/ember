/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.LendingCart;
import dev.chojo.ember.feature.federation.entity.LendingCartLine;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingRequestItem;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.entity.DocumentFile;
import dev.chojo.ember.feature.lending.entity.LendingTerms;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.ListPrices;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanDeposit;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.entity.LoanMessage;
import dev.chojo.ember.feature.lending.entity.PriceCover;
import dev.chojo.ember.feature.lending.repository.LendingCartRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.service.LendingCartService.CartLineState;
import dev.chojo.ember.feature.lending.service.LendingCartService.ProductAnswer;
import dev.chojo.ember.feature.lending.service.LendingCartService.ProductKey;
import dev.chojo.ember.feature.lending.service.LendingTermsService.EstimateLine;
import dev.chojo.ember.feature.lending.service.LendingTermsService.Resolved;
import dev.chojo.ember.feature.lending.service.LoanService.RequestLine;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Loans of a station to its own members: sending a member's own list as a request, the station lending to a member
 * directly, and what a member reads and does on their own loans.
 *
 * <p>Whatever a member borrows is drawn from the members' level: a line names gear offered to members and carries
 * the members' price, copied onto the line when
 * the loan is made so a later change of the terms leaves it alone. Names come from the station's own records, never
 * from the list. A member's own request asks for no more than the members' terms let one request ask for; the
 * station entering a loan is not held to that. A member reaches their own loans and those of the people in their care, and nobody else's.
 */
@Singleton
public class MemberLoanService {
    private static final Set<LendingStatus> OPEN =
            Set.of(LendingStatus.REQUESTED, LendingStatus.APPROVED, LendingStatus.LENT);

    private static final Logger log = LoggerFactory.getLogger(MemberLoanService.class);

    private final LendingCartRepository lists;
    private final LendingRepository requests;
    private final LoanService loans;
    private final OwnCatalogService catalog;
    private final StationRepository stations;
    private final StationMemberRepository members;
    private final LoanDocuments documents;
    private final MediaLibraryService media;

    private final LendingPeriods periods;
    private final LendingDeposits deposits;

    @Inject
    public MemberLoanService(
            LendingCartRepository lists,
            LendingRepository requests,
            LoanService loans,
            OwnCatalogService catalog,
            StationRepository stations,
            StationMemberRepository members,
            LoanDocuments documents,
            MediaLibraryService media,
            LendingPeriods periods,
            LendingDeposits deposits) {
        this.periods = periods;
        this.lists = lists;
        this.requests = requests;
        this.loans = loans;
        this.catalog = catalog;
        this.stations = stations;
        this.members = members;
        this.documents = documents;
        this.media = media;
        this.deposits = deposits;
    }

    /**
     * Sends a member's own list as one request to their station, with the list's days and occasion and its note as
     * the first message. Every line is asked again whether the members are offered it, whether it is free and
     * whether it stays within the most one request may ask for. Once sent, the list is empty.
     *
     * @param owner the member's list, whose member's name, as the station calls them now, is copied onto the loan
     * @return the loan, waiting for the station's answer
     * @throws RefusalResponse when the list is empty or being sent, has no first day, names gear of another station
     *                         or gear the members are not offered, is not free in full, or asks for more of something
     *                         than one request may
     */
    public LendingRequest checkout(CartOwner owner) {
        Integer memberId = owner.memberId();
        if (memberId == null) throw new IllegalArgumentException("Only a member's own list becomes a member loan");
        if (!lists.claimSending(owner)) {
            if (lists.lines(owner).isEmpty()) throw FederationRefusal.LENDING_CART_EMPTY.raise();
            throw FederationRefusal.LENDING_CART_BEING_SENT.raise();
        }
        try {
            var lines = lists.lines(owner);
            if (lines.isEmpty()) throw FederationRefusal.LENDING_CART_EMPTY.raise();
            LendingCart list = lists.find(owner).orElseThrow(FederationRefusal.LENDING_CART_EMPTY::raise);
            LocalDate dateFrom = list.dateFrom();
            if (dateFrom == null) throw FederationRefusal.LENDING_FIRST_DAY_MISSING.raise();
            LocalDate dateTo = Objects.requireNonNullElse(list.dateTo(), dateFrom);
            UUID own = stations.requireUid(owner.stationId());
            if (lines.stream().anyMatch(line -> !own.equals(line.lendingStationUid()))) {
                throw FederationRefusal.LENDING_OWN_STATION_ONLY.raise();
            }
            var products = offeredFor(owner.stationId(), own, lines, dateFrom, list.dateTo());
            if (lines.stream().anyMatch(line -> stateOf(line, products, lines) == CartLineState.GONE)) {
                throw FederationRefusal.LENDING_NOT_OFFERED_TO_MEMBERS.raise();
            }
            if (lines.stream().anyMatch(line -> stateOf(line, products, lines) != CartLineState.FREE)) {
                throw FederationRefusal.LENDING_CART_NOT_FREE.raise();
            }
            var loan = open(
                    owner.stationId(),
                    new LoanBorrower.Member(memberId, Objects.requireNonNullElse(loans.memberName(memberId), "")),
                    dateFrom,
                    dateTo,
                    list.occasion(),
                    memberId,
                    LendingCartService.requestLines(own, lines, products),
                    Origin.MEMBERS_REQUEST);
            lists.clear(owner);
            String first = LendingCartService.firstMessage(own, lines, products, list.note());
            if (!first.isBlank()) writeFirstMessage(loan.id(), memberId, first);
            return loan;
        } finally {
            lists.releaseSending(owner);
        }
    }

    /**
     * Writes the first message of a sent list. The loan stands and the list is empty by then, so a message that
     * cannot be written is logged rather than failing a sending that already happened.
     */
    private void writeFirstMessage(int loanId, int memberId, String message) {
        try {
            loans.sendBorrowerMessage(loanId, memberId, message);
        } catch (RuntimeException e) {
            log.warn("The first message of member loan {} was not written", loanId, e);
        }
    }

    /**
     * Lends gear of the station to one of its members directly, approved at once with pieces set aside.
     *
     * @param stationId the station
     * @param createdBy the member of the station making the loan
     * @param draft     who borrows, when and what
     * @return the loan, approved
     * @throws RefusalResponse when the borrower is no member of the station, the first day or every line is
     *                         missing, a line names gear the members are not offered, the loan is not free in full, or
     *                         the days are backwards
     */
    public LendingRequest lendToMember(int stationId, int createdBy, MemberLoanDraft draft) {
        StationMember borrower = members.findById(draft.memberId())
                .filter(found -> found.stationId() == stationId && !found.former())
                .orElseThrow(FederationRefusal.LENDING_BORROWER_NOT_A_MEMBER_HERE::raise);
        LocalDate dateFrom = draft.dateFrom();
        if (dateFrom == null) throw FederationRefusal.LENDING_FIRST_DAY_MISSING.raise();
        LocalDate dateTo = Objects.requireNonNullElse(draft.dateTo(), dateFrom);
        if (dateTo.isBefore(dateFrom)) throw FederationRefusal.LENDING_WINDOW_BACKWARDS.raise();
        var draftLines = Objects.requireNonNullElse(draft.lines(), List.<MemberLoanLine>of());
        if (draftLines.isEmpty()) throw FederationRefusal.LENDING_LOAN_WITHOUT_LINES.raise();
        UUID own = stations.requireUid(stationId);
        var asked = new ArrayList<LendingCartLine>();
        for (var line : draftLines) {
            asked.add(new LendingCartLine(
                    asked.size() + 1,
                    own,
                    line.inventoryId(),
                    line.itemId() == null ? line.artId() : null,
                    line.itemId(),
                    line.itemId() == null ? line.quantity() : 1,
                    "",
                    "",
                    null,
                    null));
        }
        var products = offeredFor(stationId, own, asked, dateFrom, draft.dateTo());
        if (asked.stream().anyMatch(line -> stateOf(line, products, asked) == CartLineState.GONE)) {
            throw FederationRefusal.LENDING_NOT_OFFERED_TO_MEMBERS.raise();
        }
        if (asked.stream().anyMatch(line -> stateOf(line, products, asked) != CartLineState.FREE)) {
            throw FederationRefusal.LENDING_LOAN_NOT_FREE.raise();
        }
        return open(
                stationId,
                new LoanBorrower.Member(borrower.id(), Objects.requireNonNullElse(loans.memberName(borrower.id()), "")),
                dateFrom,
                dateTo,
                Objects.requireNonNullElse(draft.occasion(), "").strip(),
                createdBy,
                LendingCartService.requestLines(own, asked, products),
                Origin.STATION_ENTRY);
    }

    /**
     * Where a loan to a member comes from: the member's own request, held to the most one request may ask for, or
     * the station entering it, which the maximum does not limit.
     */
    private enum Origin {
        MEMBERS_REQUEST,
        STATION_ENTRY
    }

    /**
     * Opens a loan to a member from request lines: each line given the members' price, the whole loan given the
     * estimate of those prices, a member's own request held to the most one request may ask for, and the days held
     * to the longest a loan of the lines may last. A line naming
     * one piece takes the terms of the piece's own kind where the piece has none.
     */
    private LendingRequest open(
            int stationId,
            LoanBorrower.Member borrower,
            LocalDate dateFrom,
            LocalDate dateTo,
            String occasion,
            int createdBy,
            List<RequestLine> lines,
            Origin origin) {
        Resolved resolved = catalog.membersTermsOf(stationId);
        var loanLines = new ArrayList<LoanLine>();
        for (var line : lines) {
            var found = catalog.termsOf(resolved, line.inventoryId(), line.artId(), line.itemId());
            Integer maximum = found.map(applies -> applies.maxPerRequest()).orElse(null);
            if (origin == Origin.MEMBERS_REQUEST && maximum != null && line.quantity() > maximum) {
                throw FederationRefusal.LENDING_OVER_MAXIMUM_PER_REQUEST.raise(RefusalDetail.count(maximum));
            }
            loanLines.add(new LoanLine(
                    line.inventoryId(),
                    line.itemId(),
                    line.artId(),
                    line.quantity(),
                    priceOf(found),
                    found.map(LendingTerms::depositCents).orElse(null)));
        }
        LendingPeriods.require(longestOf(stationId, resolved, lines), dateFrom, dateTo);
        Integer estimate = estimateOf(resolved, lines, dateFrom, dateTo);
        return loans.openBorrowerLoan(
                stationId,
                borrower,
                dateFrom,
                dateTo,
                occasion,
                createdBy,
                loanLines,
                estimate,
                origin == Origin.STATION_ENTRY);
    }

    /**
     * The members' prices of a member's own list as its page shows them: each line's price, a piece taking its
     * kind's where it has none of its own, and the estimate of the whole list over its days, made the way a sent
     * loan is estimated. A set line carries no price of its own; its parts count towards the estimate. Without a
     * first day there is no estimate. The deposit is the one sending the list asks; without a first day the parts of a
     * set are not known yet, so only the other lines count towards it.
     *
     * @param stationId the member's station
     * @param lines     the lines of the list
     * @param dateFrom  the list's first day, or {@code null}
     * @param dateTo    the list's last day, or {@code null} for the first
     * @return the prices
     */
    public ListPrices listPrices(
            int stationId, List<LendingCartLine> lines, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo) {
        if (lines.isEmpty()) return ListPrices.none();
        Resolved resolved = catalog.membersTermsOf(stationId);
        var byLine = new HashMap<Integer, LinePrice>();
        var lineTerms = new ArrayList<Optional<LendingTerms>>();
        long plainDeposit = 0;
        for (var line : lines) {
            if (line.setId() != null) {
                lineTerms.add(Optional.empty());
                continue;
            }
            var found = catalog.termsOf(resolved, line.inventoryId(), line.artId(), line.itemId());
            lineTerms.add(found);
            LinePrice price = priceOf(found);
            if (price != null) byLine.put(line.id(), price);
            plainDeposit += LendingDeposits.ofPieces(line.quantity(), depositPerPiece(found));
        }
        if (dateFrom == null) {
            return new ListPrices(
                    byLine,
                    null,
                    periods.daysFor(stationId, lineTerms),
                    deposits.capped(stationId, BorrowerKind.MEMBER, plainDeposit));
        }
        UUID own = stations.requireUid(stationId);
        Map<ProductKey, ProductAnswer> products = lines.stream().anyMatch(line -> line.setId() != null)
                ? offeredFor(stationId, own, lines, dateFrom, dateTo)
                : Map.of();
        var asked = LendingCartService.requestLines(own, lines, products);
        return new ListPrices(
                byLine,
                estimateOf(resolved, asked, dateFrom, Objects.requireNonNullElse(dateTo, dateFrom)),
                longestOf(stationId, resolved, asked),
                depositOf(stationId, resolved, asked));
    }

    /** The deposit request lines ask of a member, each line's deposit per piece times its count, capped. */
    private @Nullable Integer depositOf(int stationId, Resolved resolved, List<RequestLine> lines) {
        long sum = 0;
        for (var line : lines) {
            sum += LendingDeposits.ofPieces(
                    line.quantity(),
                    depositPerPiece(catalog.termsOf(resolved, line.inventoryId(), line.artId(), line.itemId())));
        }
        return deposits.capped(stationId, BorrowerKind.MEMBER, sum);
    }

    private static @Nullable Integer depositPerPiece(Optional<LendingTerms> terms) {
        return terms.map(LendingTerms::depositCents).orElse(null);
    }

    /** The days request lines may last at most, each bounded by its own terms or the station's bound. */
    private int longestOf(int stationId, Resolved resolved, List<RequestLine> lines) {
        return periods.daysFor(
                stationId,
                lines.stream()
                        .map(line -> catalog.termsOf(resolved, line.inventoryId(), line.artId(), line.itemId()))
                        .toList());
    }

    /** The members' price of terms that carry one, or {@code null}. */
    private static @Nullable LinePrice priceOf(Optional<LendingTerms> terms) {
        return terms.map(LendingTerms::price).map(LinePrice::orNull).orElse(null);
    }

    /**
     * The non-binding price of request lines over the days at the members' terms, a piece through its kind, capped
     * at what fits an integer. Where no line carries a price there is no estimate.
     */
    private @Nullable Integer estimateOf(Resolved resolved, List<RequestLine> lines, LocalDate from, LocalDate to) {
        var estimateLines = new ArrayList<EstimateLine>();
        boolean priced = false;
        for (var line : lines) {
            Integer kind = catalog.kindOf(line.artId(), line.itemId());
            priced |= priceOf(resolved.of(line.inventoryId(), kind, line.itemId())) != null;
            estimateLines.add(new EstimateLine(line.inventoryId(), kind, line.itemId(), line.quantity()));
        }
        if (!priced) return null;
        return (int) Math.min(Integer.MAX_VALUE, LendingTermsService.estimate(resolved, estimateLines, from, to));
    }

    /** The members' products the lines draw on over the days, as the list's checks and sending read them. */
    private Map<ProductKey, ProductAnswer> offeredFor(
            int stationId, UUID own, List<LendingCartLine> lines, LocalDate dateFrom, @Nullable LocalDate dateTo) {
        var inventoryIds =
                lines.stream().map(LendingCartLine::inventoryId).distinct().toList();
        Map<Integer, RemoteProduct> offered = catalog.productsOf(stationId, inventoryIds, dateFrom, dateTo);
        var answers = new HashMap<ProductKey, ProductAnswer>();
        for (int inventoryId : inventoryIds) {
            var key = new ProductKey(own, inventoryId);
            answers.put(key, new ProductAnswer(key, offered.get(inventoryId)));
        }
        return answers;
    }

    private static CartLineState stateOf(
            LendingCartLine line, Map<ProductKey, ProductAnswer> products, List<LendingCartLine> lines) {
        var answer = products.get(new ProductKey(line.lendingStationUid(), line.inventoryId()));
        return LendingCartService.checkLine(line, answer == null ? null : answer.product(), lines)
                .state();
    }

    /**
     * The day it is at the station, which decides whether a loan is overdue.
     *
     * @param stationId the station
     * @return its day
     */
    public LocalDate today(int stationId) {
        return StationFormat.today(stations.findById(stationId).orElse(null));
    }

    /**
     * The loans a member borrows and those of the people in their care, newest first.
     *
     * @param stationId the station
     * @param memberId  the member reading
     * @return the loans
     */
    public List<LendingRequest> ownLoans(int stationId, int memberId) {
        UUID own = stations.requireUid(stationId);
        return requests.findRequestsOfBorrowingMembers(reachable(memberId)).stream()
                .filter(loan -> own.equals(loan.owningStationUid()))
                .toList();
    }

    /**
     * How many loans a member or somebody in their care has open: asked for, agreed or handed out, not yet back or
     * declined.
     *
     * @param stationId the station
     * @param memberId  the member reading
     * @return the number of open loans
     */
    public int countOpenOwnLoans(int stationId, int memberId) {
        return (int) ownLoans(stationId, memberId).stream()
                .filter(loan -> OPEN.contains(loan.status()))
                .count();
    }

    /**
     * The deposits of loans a member reads, by loan id; loans that ask none are left out.
     *
     * @param loans the member's loans, already checked to be theirs
     * @return the deposits by loan id
     */
    public Map<Integer, LoanDeposit> depositsOf(List<LendingRequest> loans) {
        return deposits.of(loans.stream().map(LendingRequest::id).toList());
    }

    /**
     * One loan of a member or of somebody in their care.
     *
     * @param stationId the station
     * @param memberId  the member reading
     * @param loanId    the loan
     * @return the loan
     * @throws RefusalResponse when the loan is not one of the station's to the member or somebody in their care
     */
    public LendingRequest ownLoan(int stationId, int memberId, int loanId) {
        UUID own = stations.requireUid(stationId);
        return requests.findRequestById(loanId)
                .filter(loan -> loan.borrowerKind() == BorrowerKind.MEMBER)
                .filter(loan -> own.equals(loan.owningStationUid()))
                .filter(loan ->
                        loan.borrowerMemberId() != null && reachable(memberId).contains(loan.borrowerMemberId()))
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
    }

    /** The member and the people in their care, whose loans the member reaches. */
    private Set<Integer> reachable(int memberId) {
        var reached = new HashSet<Integer>();
        reached.add(memberId);
        for (var ward : members.findManaged(memberId)) reached.add(ward.id());
        return reached;
    }

    /** The lines of one of the member's loans, each with the price copied onto it. */
    public List<OwnLoanLine> lines(int stationId, int memberId, int loanId) {
        var loan = ownLoan(stationId, memberId, loanId);
        var prices = requests.findLinePrices(loan.id());
        return requests.findItemsByRequest(loan.id()).stream()
                .map(line -> OwnLoanLine.of(line, prices.get(line.id()), loan))
                .toList();
    }

    /**
     * Withdraws one of the member's loans while the station has not answered it.
     *
     * @throws RefusalResponse when the loan is not the member's, or was answered already
     */
    public LendingRequest withdraw(int stationId, int memberId, int loanId) {
        return loans.withdrawByMember(ownLoan(stationId, memberId, loanId).id(), memberId);
    }

    /** Every message on one of the member's loans, oldest first. */
    public List<LoanMessage> messages(int stationId, int memberId, int loanId) {
        return loans.loanMessages(ownLoan(stationId, memberId, loanId).id());
    }

    /**
     * Writes a message on one of the member's loans in the member's name.
     *
     * @throws RefusalResponse when the loan is not the member's, or the message holds no text
     */
    public LoanMessage sendMessage(int stationId, int memberId, int loanId, @Nullable String message) {
        var loan = ownLoan(stationId, memberId, loanId);
        if (message == null || message.isBlank()) throw FederationRefusal.LENDING_MESSAGE_NEEDS_TEXT.raise();
        return loans.sendBorrowerMessage(loan.id(), memberId, message.strip());
    }

    /** The documents the member reads on one of their loans: those of its kinds and pieces while it is handed over. */
    public List<InventoryAttachment> documents(int stationId, int memberId, int loanId) {
        return documents.forLoan(ownLoan(stationId, memberId, loanId).id());
    }

    /**
     * One document of one of the member's loans with its file.
     *
     * @throws RefusalResponse when the loan is not the member's, or the document is none it reads now
     */
    public DocumentFile document(int stationId, int memberId, int loanId, int attachmentId) {
        var document = documents
                .documentOf(ownLoan(stationId, memberId, loanId).id(), attachmentId)
                .orElseThrow(FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED::raise);
        MediaContent file = media.read(stationId, document.contentHash())
                .orElseThrow(FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED::raise);
        return new DocumentFile(file, document.fileName());
    }

    /**
     * A loan the station makes to one of its members.
     *
     * @param memberId the member who borrows
     * @param dateFrom the first day
     * @param dateTo   the last day, or {@code null} for the first
     * @param occasion what the loan is for, or {@code null}
     * @param lines    what is lent
     */
    public record MemberLoanDraft(
            int memberId,
            @Nullable LocalDate dateFrom,
            @Nullable LocalDate dateTo,
            @Nullable String occasion,
            @Nullable List<MemberLoanLine> lines) {}

    /**
     * One line of a loan the station makes to a member.
     *
     * @param inventoryId the inventory
     * @param artId       the kind counted, or {@code null} for the copies of the inventory or a piece
     * @param itemId      the single piece, or {@code null} for a count
     * @param quantity    how many, always one for a piece
     */
    public record MemberLoanLine(
            int inventoryId,
            @Nullable Integer artId,
            @Nullable Integer itemId,
            int quantity) {}

    /**
     * One line of a member's loan as the member reads it.
     *
     * @param label    what the line names
     * @param quantity how many
     * @param price    the prices copied onto the line with their note, or {@code null} for none
     * @param cover    the cheapest cover of the loan's days for one piece, or {@code null} without a price
     */
    public record OwnLoanLine(
            String label,
            int quantity,
            @Nullable LinePrice price,
            @Nullable PriceCover cover) {

        static OwnLoanLine of(LendingRequestItem line, @Nullable LinePrice price, LendingRequest loan) {
            return new OwnLoanLine(
                    line.label(),
                    line.quantity(),
                    price,
                    LendingTermsService.coverOf(price, loan.requestedDateFrom(), loan.requestedDateTo()));
        }
    }
}
