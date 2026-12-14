package dev.gymmetry.service;

import dev.gymmetry.domain.Member;
import dev.gymmetry.domain.Session;
import dev.gymmetry.domain.Trainer;
import dev.gymmetry.domain.WaitlistEntry;
import dev.gymmetry.enums.WaitlistStatus;
import dev.gymmetry.exception.MembershipExpiredException;
import dev.gymmetry.repository.WaitlistRepository;

import java.time.LocalDateTime;
import java.util.List;

/** FairSlot waitlist: joining, ordering, cancelling, claiming offers, and expiring them. */
public class WaitlistService {

    private final WaitlistRepository waitlistRepo;
    private final MemberService memberService;
    private final TrainerService trainerService;
    private final SessionService sessionService;
    private final SlotAvailabilityService slots;
    private final WaitlistOfferService offers;

    public WaitlistService(WaitlistRepository waitlistRepo, MemberService memberService,
                           TrainerService trainerService, SessionService sessionService,
                           SlotAvailabilityService slots, WaitlistOfferService offers) {
        this.waitlistRepo = waitlistRepo;
        this.memberService = memberService;
        this.trainerService = trainerService;
        this.sessionService = sessionService;
        this.slots = slots;
        this.offers = offers;
    }

    public WaitlistEntry joinWaitlist(int memberId, int trainerId, LocalDateTime when) {
        Member member = memberService.findMember(memberId);
        member.refreshStatus();
        if (!member.isMembershipValid()) {
            throw new MembershipExpiredException(memberId, member.getExpiryDate());
        }
        Trainer trainer = trainerService.findTrainer(trainerId);
        if (!when.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Choose a future time to join the waitlist");
        }
        if (slots.isSlotAvailable(trainerId, when)) {
            int remaining = slots.capacityOf(trainer) - slots.occupied(trainerId, when);
            throw new IllegalStateException("That time still has " + remaining + " open spot"
                    + (remaining == 1 ? "" : "s") + " — book it instead");
        }
        if (slots.memberHasConflict(member, when)) {
            throw new IllegalStateException("You already have a session at that time");
        }
        if (waitlistRepo.existsActiveForMemberSlot(memberId, trainerId, when)) {
            throw new IllegalStateException("You are already on this waitlist");
        }
        return waitlistRepo.save(new WaitlistEntry(0, member, trainer, when));
    }

    public List<WaitlistEntry> getWaitlistForMember(int memberId) {
        memberService.findMember(memberId);
        expireWaitlistOffers();
        return waitlistRepo.findByMember(memberId);
    }

    public List<WaitlistEntry> getAllWaitlist() {
        expireWaitlistOffers();
        return waitlistRepo.findAll();
    }

    public int getWaitlistPosition(WaitlistEntry entry) {
        if (!entry.isActive()) return 0;
        int position = 1;
        for (WaitlistEntry waiting : waitlistRepo.findActiveBySlot(
                entry.getTrainer().getId(), entry.getScheduledAt())) {
            if (waiting.getId() == entry.getId()) return position;
            position++;
        }
        return 0;
    }

    public WaitlistEntry cancelWaitlist(int id) {
        WaitlistEntry entry = findWaitlistEntry(id);
        if (!entry.isActive()) {
            throw new IllegalStateException("This waitlist entry is no longer active");
        }
        boolean wasOffered = entry.getStatus() == WaitlistStatus.OFFERED;
        entry.cancel();
        waitlistRepo.update(entry);
        if (wasOffered) offers.offerNextForSlot(entry.getTrainer().getId(), entry.getScheduledAt());
        return entry;
    }

    public Session claimWaitlist(int id) {
        WaitlistEntry entry = findWaitlistEntry(id);
        if (entry.isOfferExpired()) {
            entry.expireOffer();
            waitlistRepo.update(entry);
            offers.offerNextForSlot(entry.getTrainer().getId(), entry.getScheduledAt());
            throw new IllegalStateException("This offer has expired");
        }
        if (entry.getStatus() != WaitlistStatus.OFFERED) {
            throw new IllegalStateException("This waitlist entry does not have an open offer");
        }
        Session session = sessionService.bookFromOffer(entry.getMember().getId(),
                entry.getTrainer().getId(), entry.getScheduledAt());
        entry.book();
        waitlistRepo.update(entry);
        return session;
    }

    public int expireWaitlistOffers() {
        int expired = 0;
        for (WaitlistEntry entry : waitlistRepo.findOffered()) {
            if (!entry.isOfferExpired()) continue;
            entry.expireOffer();
            waitlistRepo.update(entry);
            expired++;
            offers.offerNextForSlot(entry.getTrainer().getId(), entry.getScheduledAt());
        }
        return expired;
    }

    private WaitlistEntry findWaitlistEntry(int id) {
        WaitlistEntry entry = waitlistRepo.findById(id);
        if (entry == null) throw new IllegalArgumentException("Waitlist entry not found: " + id);
        return entry;
    }
}
