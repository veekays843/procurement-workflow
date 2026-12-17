package io.github.veekays843.procurement.infrastructure.persistence;

import io.github.veekays843.procurement.domain.ApprovalRule;
import io.github.veekays843.procurement.domain.PurchaseOrder;
import io.github.veekays843.procurement.domain.Repositories;
import io.github.veekays843.procurement.domain.Requisition;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.util.UUID;

/**
 * Spring Data generates these at startup. Each one satisfies a domain repository interface
 * because the method signatures match, so the domain never depends on Spring Data.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(considerNestedRepositories = true)
class JpaRepositories {

    interface JpaRequisitionRepository
            extends JpaRepository<Requisition, UUID>, Repositories.RequisitionRepository {
    }

    interface JpaPurchaseOrderRepository
            extends JpaRepository<PurchaseOrder, UUID>, Repositories.PurchaseOrderRepository {
    }

    interface JpaApprovalRuleRepository
            extends JpaRepository<ApprovalRule, UUID>, Repositories.ApprovalRuleRepository {
    }
}
