package com.example.Society.Service;

import com.example.Society.Config.ExpenseApprovalStatus;
import com.example.Society.DTO.ExpenseRequestDTO;
import com.example.Society.DTO.ExpenseResponseDTO;
import com.example.Society.Exception.ResourceNotFoundException;
import com.example.Society.Model.Expense;
import com.example.Society.Model.Society;
import com.example.Society.Repository.ExpenseRepository;
import com.example.Society.Repository.SocietyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final SocietyRepository societyRepository;

    public ExpenseService(ExpenseRepository expenseRepository,
                          SocietyRepository societyRepository) {
        this.expenseRepository = expenseRepository;
        this.societyRepository = societyRepository;
    }

    @Transactional
    public ExpenseResponseDTO create(ExpenseRequestDTO request) {
        Society society = societyRepository.findById(request.getSocietyId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Society not found with id: " + request.getSocietyId()));

        Expense expense = new Expense();
        expense.setSociety(society);
        apply(expense, request);
        expense.setApprovalStatus(ExpenseApprovalStatus.PENDING);
        return map(expenseRepository.save(expense));
    }

    @Transactional(readOnly = true)
    public List<ExpenseResponseDTO> getAll(Long societyId) {
        List<Expense> expenses = societyId == null
                ? expenseRepository.findAll()
                : expenseRepository.findBySocietyIdOrderByExpenseDateDesc(societyId);
        return expenses.stream().map(this::map).toList();
    }

    @Transactional(readOnly = true)
    public ExpenseResponseDTO getById(Long id) {
        return map(findExpense(id));
    }

    @Transactional
    public ExpenseResponseDTO update(Long id, ExpenseRequestDTO request) {
        Expense expense = findExpense(id);
        if (expense.getApprovalStatus() != ExpenseApprovalStatus.PENDING) {
            throw new IllegalArgumentException(
                    "Only pending expenses can be edited");
        }

        if (!expense.getSociety().getId().equals(request.getSocietyId())) {
            Society society = societyRepository.findById(request.getSocietyId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Society not found with id: " + request.getSocietyId()));
            expense.setSociety(society);
        }

        apply(expense, request);
        return map(expenseRepository.save(expense));
    }

    @Transactional
    public ExpenseResponseDTO approve(Long id, String approver) {
        Expense expense = findExpense(id);
        requirePending(expense);
        expense.setApprovalStatus(ExpenseApprovalStatus.APPROVED);
        expense.setApprovedBy(approver);
        expense.setApprovedAt(LocalDateTime.now());
        expense.setRejectionReason(null);
        return map(expenseRepository.save(expense));
    }

    @Transactional
    public ExpenseResponseDTO reject(Long id, String reason, String approver) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Rejection reason is required");
        }
        Expense expense = findExpense(id);
        requirePending(expense);
        expense.setApprovalStatus(ExpenseApprovalStatus.REJECTED);
        expense.setApprovedBy(approver);
        expense.setApprovedAt(LocalDateTime.now());
        expense.setRejectionReason(reason.trim());
        return map(expenseRepository.save(expense));
    }

    @Transactional
    public void delete(Long id) {
        Expense expense = findExpense(id);
        if (expense.getApprovalStatus() == ExpenseApprovalStatus.APPROVED) {
            throw new IllegalArgumentException(
                    "Approved expenses cannot be deleted");
        }
        expenseRepository.delete(expense);
    }

    private Expense findExpense(Long id) {
        return expenseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Expense not found with id: " + id));
    }

    private void requirePending(Expense expense) {
        if (expense.getApprovalStatus() != ExpenseApprovalStatus.PENDING) {
            throw new IllegalArgumentException(
                    "Only pending expenses can be approved or rejected");
        }
    }

    private void apply(Expense expense, ExpenseRequestDTO request) {
        expense.setExpenseName(request.getExpenseName().trim());
        expense.setCategory(request.getCategory().trim());
        expense.setAmount(request.getAmount());
        expense.setExpenseDate(request.getExpenseDate());
        expense.setPaidTo(request.getPaidTo());
        expense.setDescription(request.getDescription());
        expense.setPaymentMode(request.getPaymentMode());
    }

    private ExpenseResponseDTO map(Expense expense) {
        ExpenseResponseDTO dto = new ExpenseResponseDTO();
        dto.setId(expense.getId());
        dto.setSocietyId(expense.getSociety().getId());
        dto.setSocietyName(expense.getSociety().getSocietyName());
        dto.setExpenseName(expense.getExpenseName());
        dto.setCategory(expense.getCategory());
        dto.setAmount(expense.getAmount());
        dto.setExpenseDate(expense.getExpenseDate());
        dto.setPaidTo(expense.getPaidTo());
        dto.setDescription(expense.getDescription());
        dto.setPaymentMode(expense.getPaymentMode());
        dto.setApprovalStatus(expense.getApprovalStatus());
        dto.setApprovedBy(expense.getApprovedBy());
        dto.setApprovedAt(expense.getApprovedAt());
        dto.setRejectionReason(expense.getRejectionReason());
        dto.setCreatedAt(expense.getCreatedAt());
        return dto;
    }
}
