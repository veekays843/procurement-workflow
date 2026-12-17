package io.github.veekays843.procurement.web;

import io.github.veekays843.procurement.application.RequisitionService;
import io.github.veekays843.procurement.application.Views.RequisitionView;
import io.github.veekays843.procurement.web.Requests.Decision;
import io.github.veekays843.procurement.web.Requests.RequisitionBody;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static io.github.veekays843.procurement.web.Requests.actor;

@RestController
@RequestMapping("/api/requisitions")
class RequisitionController {

    private final RequisitionService service;

    RequisitionController(RequisitionService service) {
        this.service = service;
    }

    @GetMapping
    List<RequisitionView> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    RequisitionView get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    RequisitionView create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody RequisitionBody body) {
        return service.create(actor(jwt), body.title(), body.lineItems());
    }

    @PutMapping("/{id}")
    RequisitionView edit(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                         @Valid @RequestBody RequisitionBody body) {
        return service.edit(actor(jwt), id, body.title(), body.lineItems());
    }

    @PostMapping("/{id}/submit")
    RequisitionView submit(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.submit(actor(jwt), id);
    }

    @PostMapping("/{id}/approve")
    RequisitionView approve(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                            @Valid @RequestBody(required = false) Decision decision) {
        return service.approve(actor(jwt), id, decision == null ? null : decision.comment());
    }

    @PostMapping("/{id}/return")
    RequisitionView returnForChanges(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                     @Valid @RequestBody Decision decision) {
        return service.returnForChanges(actor(jwt), id, decision.comment());
    }

    @PostMapping("/{id}/reject")
    RequisitionView reject(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                           @Valid @RequestBody Decision decision) {
        return service.reject(actor(jwt), id, decision.comment());
    }
}
