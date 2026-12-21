package com.example.Society.Controller;

import com.example.Society.DTO.ExpenseRequestDTO;
import com.example.Society.DTO.ExpenseResponseDTO;
import com.example.Society.Service.ExpenseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseResponseDTO create(@Valid @RequestBody ExpenseRequestDTO request) {
        return expenseService.create(request);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @GetMapping
    public List<ExpenseResponseDTO> getAll(@RequestParam(required = false) Long societyId) {
        return expenseService.getAll(societyId);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @GetMapping("/{id}")
    public ExpenseResponseDTO getById(@PathVariable Long id) {
        return expenseService.getById(id);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @PutMapping("/{id}")
    public ExpenseResponseDTO update(@PathVariable Long id,
                                     @Valid @RequestBody ExpenseRequestDTO request) {
        return expenseService.update(id, request);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @PostMapping("/{id}/approve")
    public ExpenseResponseDTO approve(@PathVariable Long id, Authentication auth) {
        return expenseService.approve(id, auth.getName());
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @PostMapping("/{id}/reject")
    public ExpenseResponseDTO reject(@PathVariable Long id,
                                     @RequestParam String reason,
                                     Authentication auth) {
        return expenseService.reject(id, reason, auth.getName());
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        expenseService.delete(id);
    }
}
