package dev.gymmetry.repository;

import dev.gymmetry.domain.BasicPlan;
import dev.gymmetry.domain.Member;
import dev.gymmetry.domain.MembershipPlan;
import dev.gymmetry.domain.PremiumPlan;
import dev.gymmetry.domain.VipPlan;
import dev.gymmetry.enums.MembershipStatus;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Persistence contract for member data; services depend on this, not on JDBC. */
public interface MemberRepository {
    Member save(Member m);
    Member findById(int id);
    List<Member> findAll();
    void update(Member m);
}
