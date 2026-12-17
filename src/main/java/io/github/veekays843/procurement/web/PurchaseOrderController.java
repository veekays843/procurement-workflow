package io.github.veekays843.procurement.web;

import io.github.veekays843.procurement.application.PurchaseOrderService;
import io.github.veekays843.procurement.application.Views.PurchaseOrderView;
import io.github.veekays843.procurement.web.Requests.IssueOrder;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static io.github.veekays843.procurement.web.Requests.actor;

@RestController
class PurchaseOrderController {

    private final PurchaseOrderService service;

    PurchaseOrderController(PurchaseOrderService service) {
        this.service = service;
    }

    @PostMapping("/api/requisitions/{requisitionId}/purchase-order")
    @ResponseStatus(HttpStatus.CREATED)
    PurchaseOrderView issue(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID requisitionId,
                            @Valid @RequestBody IssueOrder body) {
        return service.issue(actor(jwt), requisitionId, body.supplierName());
    }

    @GetMapping("/api/purchase-orders")
    List<PurchaseOrderView> list() {
        return service.list();
    }

    @GetMapping("/api/purchase-orders/{id}")
    PurchaseOrderView get(@PathVariable UUID id) {
        return service.get(id);
    }
}
