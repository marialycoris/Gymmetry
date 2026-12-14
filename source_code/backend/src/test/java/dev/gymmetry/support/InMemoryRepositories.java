package dev.gymmetry.support;

import dev.gymmetry.domain.*;
import dev.gymmetry.enums.Role;
import dev.gymmetry.repository.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * In-memory implementations of the repository interfaces, so the service layer can be tested
 * without PostgreSQL. This is possible because services depend on interfaces (Dependency Inversion).
 */
public final class InMemoryRepositories {

    private InMemoryRepositories() {}

    public static class Members implements MemberRepository {
        private final Map<Integer, Member> store = new LinkedHashMap<>();
        private int nextId = 1000;

        @Override public Member save(Member m) {
            Member saved = m.getId() == 0 ? new Member(nextId++, m.getName(), m.getEmail(), m.getPlan()) : m;
            store.put(saved.getId(), saved);
            return saved;
        }
        @Override public Member findById(int id) { return store.get(id); }
        @Override public List<Member> findAll() { return new ArrayList<>(store.values()); }
        @Override public void update(Member m) { store.put(m.getId(), m); }
    }

    public static class Trainers implements TrainerRepository {
        private final Map<Integer, Trainer> store = new LinkedHashMap<>();
        private int nextId = 2000;

        @Override public Trainer save(Trainer t) {
            Trainer saved = t.getId() == 0 ? new Trainer(nextId++, t.getName(), t.getEmail()) : t;
            if (t.getId() == 0) t.getSpecialties().forEach(saved::addSpecialty);
            store.put(saved.getId(), saved);
            return saved;
        }
        @Override public Trainer findById(int id) { return store.get(id); }
        @Override public void update(Trainer t) { store.put(t.getId(), t); }
        @Override public List<Trainer> findAll() { return new ArrayList<>(store.values()); }
    }

    public static class Sessions implements SessionRepository {
        private final Map<Integer, Session> store = new LinkedHashMap<>();
        private int nextId = 1;

        @Override public Session save(Session s) { s.setId(nextId++); store.put(s.getId(), s); return s; }
        @Override public void update(Session s) { store.put(s.getId(), s); }
        @Override public Session findById(int id) { return store.get(id); }
        @Override public List<Session> findAll() { return new ArrayList<>(store.values()); }
    }

    public static class Payments implements PaymentRepository {
        private final List<Payment> store = new ArrayList<>();

        @Override public void save(Payment p) { store.add(p); }
        @Override public List<Payment> findAll() { return new ArrayList<>(store); }
        @Override public List<Payment> findByMember(int memberId) {
            return store.stream().filter(p -> p.getMember().getId() == memberId).collect(Collectors.toList());
        }
    }

    public static class Attendance implements AttendanceRepository {
        private final Map<Integer, AttendanceRecord> bySession = new LinkedHashMap<>();

        @Override public void save(AttendanceRecord a) { bySession.put(a.getSession().getId(), a); }
        @Override public List<AttendanceRecord> findAll() { return new ArrayList<>(bySession.values()); }
        @Override public AttendanceRecord findBySession(int sessionId) { return bySession.get(sessionId); }
        @Override public boolean existsBySession(int sessionId) { return bySession.containsKey(sessionId); }
        @Override public void deleteBySession(int sessionId) { bySession.remove(sessionId); }
    }

    public static class Waitlist implements WaitlistRepository {
        private final Map<Integer, WaitlistEntry> store = new LinkedHashMap<>();
        private int nextId = 1;

        @Override public WaitlistEntry save(WaitlistEntry e) { e.setId(nextId++); store.put(e.getId(), e); return e; }
        @Override public void update(WaitlistEntry e) { store.put(e.getId(), e); }
        @Override public WaitlistEntry findById(int id) { return store.get(id); }
        @Override public List<WaitlistEntry> findAll() { return new ArrayList<>(store.values()); }
        @Override public List<WaitlistEntry> findByMember(int memberId) {
            return store.values().stream().filter(e -> e.getMember().getId() == memberId).collect(Collectors.toList());
        }
        @Override public List<WaitlistEntry> findActiveBySlot(int trainerId, LocalDateTime at) {
            return store.values().stream()
                    .filter(WaitlistEntry::isActive)
                    .filter(e -> e.getTrainer().getId() == trainerId && e.getScheduledAt().equals(at))
                    .collect(Collectors.toList());
        }
        @Override public boolean existsActiveForMemberSlot(int memberId, int trainerId, LocalDateTime at) {
            return findActiveBySlot(trainerId, at).stream().anyMatch(e -> e.getMember().getId() == memberId);
        }
        @Override public List<WaitlistEntry> findOffered() {
            return store.values().stream()
                    .filter(e -> e.getStatus() == dev.gymmetry.enums.WaitlistStatus.OFFERED)
                    .collect(Collectors.toList());
        }
    }

    public static class Users implements UserRepository {
        private final Map<String, User> store = new LinkedHashMap<>();

        @Override public void save(User u) { store.put(u.getUsername(), u); }
        @Override public void rename(String oldUsername, String newUsername) {
            User u = store.remove(oldUsername);
            if (u != null) { u.setUsername(newUsername); store.put(newUsername, u); }
        }
        @Override public User findByUsername(String username) { return store.get(username); }
        @Override public User findByPerson(Role role, int personId) {
            return store.values().stream()
                    .filter(u -> u.getRole() == role && u.getPerson().getId() == personId)
                    .findFirst().orElse(null);
        }
        @Override public List<User> findAll() { return new ArrayList<>(store.values()); }
        @Override public void update(User u) { store.put(u.getUsername(), u); }
    }
}
