package dev.gymmetry.service;

import dev.gymmetry.domain.Member;
import dev.gymmetry.domain.MembershipPlan;
import dev.gymmetry.domain.User;
import dev.gymmetry.enums.MembershipStatus;
import dev.gymmetry.exception.MemberNotFoundException;
import dev.gymmetry.repository.MemberRepository;

import java.time.LocalDate;
import java.util.List;

/** Member registration, profile and plan changes, renewal, and login-account management for members. */
public class MemberService {

    private final MemberRepository memberRepo;
    private final AuthService authService;

    public MemberService(MemberRepository memberRepo, AuthService authService) {
        this.memberRepo = memberRepo;
        this.authService = authService;
    }

    public Member registerMember(String name, String email,
                                 MembershipPlan plan,
                                 String username, String password) {
        return registerMember(new Member(0, name, email, plan), username, password);
    }

    public Member registerMember(Member member, String username, String password) {
        member.activate(LocalDate.now());
        Member m = memberRepo.save(member); // returns with real ID
        authService.createUser(username, password, m, true);
        return m;
    }

    public Member findMember(int id) {
        Member m = memberRepo.findById(id);
        if (m == null) throw new MemberNotFoundException(id);
        return m;
    }

    public List<Member> getAllMembers() {
        return memberRepo.findAll();
    }

    public Member updateMemberDetails(int id, String firstName, String lastName,
                                      LocalDate dateOfBirth, String gender, String address,
                                      String contactNumber, String emergencyContactNumber,
                                      String medicalCondition) {
        Member m = findMember(id);
        m.setFirstName(firstName);
        m.setLastName(lastName);
        m.setDateOfBirth(dateOfBirth);
        m.setGender(gender);
        m.setAddress(address);
        m.setContactNumber(contactNumber);
        m.setEmergencyContactNumber(emergencyContactNumber);
        m.setMedicalCondition(medicalCondition);
        memberRepo.update(m);
        return m;
    }

    public void updateMemberPlan(int id, MembershipPlan plan) {
        Member m = findMember(id);
        m.setPlan(plan);
        memberRepo.update(m);
    }

    public void renewMember(int id) {
        Member m = findMember(id);
        m.renew(m.getPlan(), LocalDate.now());
        memberRepo.update(m);
    }

    /** Called after a payment: first payment activates the membership, later ones renew it. */
    public void activateOrRenew(Member member, MembershipPlan plan) {
        if (member.getMembershipStatus() == MembershipStatus.PENDING_PAYMENT) {
            member.setPlan(plan);
            member.activate(LocalDate.now());
        } else {
            member.renew(plan, LocalDate.now());
        }
        memberRepo.update(member);
    }

    public void setMemberActive(int id, boolean active) {
        User user = requireUser(findMember(id));
        if (active) authService.enableUser(user);
        else authService.disableUser(user);
    }

    public User findMemberUser(int id) {
        Member m = findMember(id);
        return authService.findByPerson(m.getRole(), m.getId());
    }

    public void renameMemberUser(int id, String oldUsername, String newUsername) {
        if (newUsername == null || newUsername.isBlank() || newUsername.equals(oldUsername)) return;
        authService.renameUsername(requireUser(findMember(id)), newUsername);
    }

    public void setMemberPassword(int id, String newPassword) {
        authService.adminSetPassword(requireUser(findMember(id)), newPassword);
    }

    private User requireUser(Member m) {
        User user = authService.findByPerson(m.getRole(), m.getId());
        if (user == null) throw new IllegalStateException("No login account for member " + m.getId());
        return user;
    }
}
