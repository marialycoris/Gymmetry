package dev.gymmetry.repository;

import dev.gymmetry.domain.Member;
import dev.gymmetry.domain.Trainer;
import dev.gymmetry.domain.WaitlistEntry;
import dev.gymmetry.enums.WaitlistStatus;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Persistence contract for waitlist data; services depend on this, not on JDBC. */
public interface WaitlistRepository {
    WaitlistEntry save(WaitlistEntry entry);
    void update(WaitlistEntry entry);
    WaitlistEntry findById(int id);
    List<WaitlistEntry> findAll();
    List<WaitlistEntry> findByMember(int memberId);
    List<WaitlistEntry> findActiveBySlot(int trainerId, LocalDateTime scheduledAt);
    boolean existsActiveForMemberSlot(int memberId, int trainerId, LocalDateTime scheduledAt);
    List<WaitlistEntry> findOffered();
}
