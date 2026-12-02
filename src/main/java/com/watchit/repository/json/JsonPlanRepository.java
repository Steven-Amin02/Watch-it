package com.watchit.repository.json;

import com.watchit.domain.model.Plan;
import com.watchit.domain.model.PlanTier;
import com.watchit.repository.PlanRepository;

import java.nio.file.Path;

public final class JsonPlanRepository extends AbstractJsonRepository<Plan, PlanTier> implements PlanRepository {

    public JsonPlanRepository(Path filePath) {
        super(filePath, Plan.class, Plan::getTier);
    }
}
