package dev.gymmetry.service;

import dev.gymmetry.domain.Member;
import dev.gymmetry.domain.Payment;
import dev.gymmetry.domain.Session;
import dev.gymmetry.enums.PaymentStatus;
import dev.gymmetry.enums.SessionStatus;
import dev.gymmetry.repository.MemberRepository;
import dev.gymmetry.repository.PaymentRepository;
import dev.gymmetry.repository.SessionRepository;

import java.util.Map;
import java.util.stream.Collectors;

/** Read-only aggregate figures for administrator reports. */
public class ReportService {

    private final PaymentRepository paymentRepo;
    private final SessionRepository sessionRepo;
    private final MemberRepository memberRepo;

    public ReportService(PaymentRepository paymentRepo, SessionRepository sessionRepo,
                         MemberRepository memberRepo) {
        this.paymentRepo = paymentRepo;
        this.sessionRepo = sessionRepo;
        this.memberRepo = memberRepo;
    }

    public double getTotalRevenue() {
        return paymentRepo.findAll().stream()
                .filter(p -> p.getStatus() == PaymentStatus.PAID)
                .mapToDouble(Payment::getAmount)
                .sum();
    }

    public Map<SessionStatus, Long> countSessionsByStatus() {
        return sessionRepo.findAll().stream()
                .collect(Collectors.groupingBy(Session::getStatus, Collectors.counting()));
    }

    public Map<String, Long> countMembersByPlan() {
        return memberRepo.findAll().stream()
                .collect(Collectors.groupingBy(
                        m -> m.getPlan().getName(),
                        Collectors.counting()));
    }
}
