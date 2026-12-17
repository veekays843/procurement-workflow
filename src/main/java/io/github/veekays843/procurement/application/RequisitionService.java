package io.github.veekays843.procurement.application;

import io.github.veekays843.procurement.application.Views.RequisitionView;
import io.github.veekays843.procurement.domain.Actor;
import io.github.veekays843.procurement.domain.ApprovalRule;
import io.github.veekays843.procurement.domain.DomainException;
import io.github.veekays843.procurement.domain.LineItem;
import io.github.veekays843.procurement.domain.Repositories.ApprovalRuleRepository;
import io.github.veekays843.procurement.domain.Repositories.AuditLog;
import io.github.veekays843.procurement.domain.Repositories.DocumentNumbers;
import io.github.veekays843.procurement.domain.Repositories.RequisitionRepository;
import io.github.veekays843.procurement.domain.Requisition;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Requisition use cases. Each public method is one transaction, including its audit event. */
@Service
@Transactional
public class RequisitionService {

    private final RequisitionRepository requisitions;
    private final ApprovalRuleRepository rules;
    private final DocumentNumbers numbers;
    private final AuditLog audit;

    public RequisitionService(RequisitionRepository requisitions, ApprovalRuleRepository rules,
                              DocumentNumbers numbers, AuditLog audit) {
        this.requisitions = requisitions;
        this.rules = rules;
        this.numbers = numbers;
        this.audit = audit;
    }

    public RequisitionView create(Actor actor, String title, List<LineItem> lines) {
        String number = numbers.next(actor.organizationId(), "PR");
        Requisition requisition = requisitions.save(
                new Requisition(actor.organizationId(), number, title, actor.username(), lines));
        audit.record(actor, "REQUISITION_CREATED", "requisition", requisition.id(), number);
        return RequisitionView.of(requisition);
    }

    public RequisitionView edit(Actor actor, UUID id, String title, List<LineItem> lines) {
        return change(actor, id, "REQUISITION_EDITED", null, r -> r.edit(actor, title, lines));
    }

    public RequisitionView submit(Actor actor, UUID id) {
        List<ApprovalRule> chain = rules.findAll();
        return change(actor, id, "REQUISITION_SUBMITTED", null, r -> r.submit(actor, chain));
    }

    public RequisitionView approve(Actor actor, UUID id, String comment) {
        return change(actor, id, "REQUISITION_APPROVED", comment, r -> r.approve(actor, comment));
    }

    public RequisitionView returnForChanges(Actor actor, UUID id, String comment) {
        return change(actor, id, "REQUISITION_RETURNED", comment, r -> r.returnForChanges(actor, comment));
    }

    public RequisitionView reject(Actor actor, UUID id, String comment) {
        return change(actor, id, "REQUISITION_REJECTED", comment, r -> r.reject(actor, comment));
    }

    @Transactional(readOnly = true)
    public RequisitionView get(UUID id) {
        return RequisitionView.of(load(id));
    }

    @Transactional(readOnly = true)
    public List<RequisitionView> list() {
        return requisitions.findAllByOrderByCreatedAtDesc().stream().map(RequisitionView::of).toList();
    }

    /** Load, apply one domain operation, save, audit: the shape of every state change. */
    private RequisitionView change(Actor actor, UUID id, String action, String detail,
                                   Consumer<Requisition> operation) {
        Requisition requisition = load(id);
        operation.accept(requisition);
        requisitions.save(requisition);
        audit.record(actor, action, "requisition", id, detail);
        return RequisitionView.of(requisition);
    }

    private Requisition load(UUID id) {
        return requisitions.findById(id).orElseThrow(() -> DomainException.notFound("Requisition"));
    }
}
