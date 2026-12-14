package dev.gymmetry.service;

import dev.gymmetry.domain.Admin;
import dev.gymmetry.domain.Member;
import dev.gymmetry.domain.MembershipPlan;
import dev.gymmetry.domain.Payment;
import dev.gymmetry.enums.PaymentMethod;
import dev.gymmetry.repository.PaymentRepository;

import java.util.List;

/** Records membership payments and triggers the resulting activation or renewal. */
public class PaymentService {

    private final PaymentRepository paymentRepo;
    private final MemberService memberService;

    public PaymentService(PaymentRepository paymentRepo, MemberService memberService) {
        this.paymentRepo = paymentRepo;
        this.memberService = memberService;
    }

    public Payment recordPayment(int memberId, MembershipPlan plan,
                                 double amount, PaymentMethod method,
                                 Admin recordedBy) {
        Member member = memberService.findMember(memberId);

        // Save payment (id = 0, DB will assign)
        Payment payment = new Payment(0, member, plan, amount, method, recordedBy);
        paymentRepo.save(payment);

        memberService.activateOrRenew(member, plan);
        return payment;
    }

    public List<Payment> getAllPayments() {
        return paymentRepo.findAll();
    }
}
