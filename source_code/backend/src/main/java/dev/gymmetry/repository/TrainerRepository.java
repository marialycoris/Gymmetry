package dev.gymmetry.repository;

import dev.gymmetry.domain.Trainer;
import java.util.ArrayList;
import java.util.List;

/** Persistence contract for trainer data; services depend on this, not on JDBC. */
public interface TrainerRepository {
    Trainer save(Trainer t);
    Trainer findById(int id);
    void update(Trainer t);
    List<Trainer> findAll();
}
