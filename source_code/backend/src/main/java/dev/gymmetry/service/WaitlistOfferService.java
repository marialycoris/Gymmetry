package dev.gymmetry.service;

import dev.gymmetry.domain.WaitlistEntry;
import dev.gymmetry.enums.WaitlistStatus;
import dev.gymmetry.repository.WaitlistRepository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Offers a freed slot to the next waiting member. Shared by the session and waitlist services,
 * which keeps them from depending on each other.
 */
public class WaitlistOfferService {

    private static final int WAITLIST_OFFER_HOURS = 24;

    private final WaitlistRepository waitlistRepo;
    private final SlotAvailabilityService slots;

    public WaitlistOfferService(WaitlistRepository waitlistRepo, SlotAvailabilityService slots) {
        this.waitlistRepo = waitlistRepo;
        this.slots = slots;
    }

    public void offerNextForSlot(int trainerId, LocalDateTime when) {
        if (!slots.isSlotAvailable(trainerId, when)) return;
        List<WaitlistEntry> entries = waitlistRepo.findActiveBySlot(trainerId, when);
        for (WaitlistEntry entry : entries) {
            if (entry.getStatus() != WaitlistStatus.OFFERED) continue;
            if (!entry.isOfferExpired()) return;
            entry.expireOffer();
            waitlistRepo.update(entry);
        }
        for (WaitlistEntry entry : entries) {
            if (entry.getStatus() != WaitlistStatus.WAITING) continue;
            entry.offer(LocalDateTime.now().plusHours(WAITLIST_OFFER_HOURS));
            waitlistRepo.update(entry);
            return;
        }
    }
}
