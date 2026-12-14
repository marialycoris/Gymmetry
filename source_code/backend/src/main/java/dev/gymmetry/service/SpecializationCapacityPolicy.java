package dev.gymmetry.service;

import dev.gymmetry.domain.Trainer;

import java.util.Map;

/** Slot capacity is determined by the trainer's primary specialization. */
public class SpecializationCapacityPolicy implements SlotCapacityPolicy {

    private static final int DEFAULT_SLOT_CAPACITY = 1;
    private static final Map<String, Integer> CAPACITIES = Map.of(
            "Strength and Conditioning", 3,
            "Fitness Nutrition / Nutrition Coaching", 1,
            "Corrective Exercise Specialist (CES)", 1,
            "Weight Management & Fat Loss", 3,
            "Senior Fitness", 4,
            "Youth Fitness", 6,
            "Group Exercise & Boot Camp", 15,
            "Bodybuilding / Physique Coaching", 2);

    @Override
    public int capacityFor(Trainer trainer) {
        return CAPACITIES.getOrDefault(trainer.getPrimarySpecialty(), DEFAULT_SLOT_CAPACITY);
    }
}
