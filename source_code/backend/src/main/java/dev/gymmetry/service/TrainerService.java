package dev.gymmetry.service;

import dev.gymmetry.domain.Trainer;
import dev.gymmetry.domain.User;
import dev.gymmetry.enums.AccountStatus;
import dev.gymmetry.enums.Role;
import dev.gymmetry.exception.TrainerNotFoundException;
import dev.gymmetry.repository.TrainerRepository;

import java.util.List;

/** Trainer registration, profile updates, and login-account management for trainers. */
public class TrainerService {

    private final TrainerRepository trainerRepo;
    private final AuthService authService;

    public TrainerService(TrainerRepository trainerRepo, AuthService authService) {
        this.trainerRepo = trainerRepo;
        this.authService = authService;
    }

    public Trainer registerTrainer(String name, String email,
                                   String username, String password) {
        return registerTrainer(name, email, null, username, password);
    }

    public Trainer registerTrainer(String name, String email, String specialty,
                                   String username, String password) {
        Trainer t = new Trainer(0, name, email); // temp ID
        if (specialty != null && !specialty.isBlank()) t.addSpecialty(specialty);
        return registerTrainer(t, username, password);
    }

    public Trainer registerTrainer(Trainer trainer, String username, String password) {
        Trainer t = trainerRepo.save(trainer);
        authService.createUser(username, password, t, true);
        return t;
    }

    public Trainer updateTrainer(int id, String name, String email, String specialty) {
        findTrainer(id); // ensures the trainer exists
        Trainer updated = new Trainer(id, name, email);
        if (specialty != null && !specialty.isBlank()) updated.addSpecialty(specialty);
        trainerRepo.update(updated);
        return trainerRepo.findById(id);
    }

    public Trainer findTrainer(int id) {
        Trainer t = trainerRepo.findById(id);
        if (t == null) throw new TrainerNotFoundException(id);
        return t;
    }

    public List<Trainer> getAllTrainers() {
        return trainerRepo.findAll();
    }

    public void setTrainerActive(int trainerId, boolean active) {
        User user = requireUser(findTrainer(trainerId));
        if (active) authService.enableUser(user);
        else authService.disableUser(user);
    }

    public User findTrainerUser(int trainerId) {
        Trainer t = findTrainer(trainerId);
        return authService.findByPerson(t.getRole(), t.getId());
    }

    public void setTrainerPassword(int trainerId, String newPassword) {
        authService.adminSetPassword(requireUser(findTrainer(trainerId)), newPassword);
    }

    /** A trainer is bookable unless their login account has been disabled. */
    public boolean isTrainerActive(Trainer trainer) {
        User user = authService.findByPerson(Role.TRAINER, trainer.getId());
        return user == null || user.getAccountStatus() != AccountStatus.DISABLED;
    }

    private User requireUser(Trainer t) {
        User user = authService.findByPerson(t.getRole(), t.getId());
        if (user == null) throw new IllegalStateException("No login account for trainer " + t.getId());
        return user;
    }
}
