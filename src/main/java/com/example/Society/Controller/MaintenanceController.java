package com.example.Society.Controller;

import com.example.Society.DTO.MaintenanceBulkRequestDTO;
import com.example.Society.DTO.MaintenanceRequestDTO;
import com.example.Society.DTO.MaintenanceResponseDTO;
import com.example.Society.DTO.RejectMaintenanceRequestDTO;
import com.example.Society.Service.MaintenanceService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/maintenance")
public class MaintenanceController {

    private final MaintenanceService maintenanceService;

    public MaintenanceController(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN')")
    @GetMapping
    public List<MaintenanceResponseDTO> getAllMaintenance(){
        return maintenanceService.getAllMaintenanceBills();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public MaintenanceResponseDTO createMaintenanceBill(@Valid @RequestBody MaintenanceRequestDTO maintenanceRequestDTO){
        return maintenanceService.createMaintenanceBill(maintenanceRequestDTO);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/generate")
    public List<MaintenanceResponseDTO> generateMaintenanceBills(@Valid @RequestBody MaintenanceBulkRequestDTO maintenanceRequestDTO){
        return maintenanceService.generateMaintenanceBillsForAllFlats(maintenanceRequestDTO);
    }

    @GetMapping("/my-bills")
    @PreAuthorize("hasRole('MEMBER')")
    public List<MaintenanceResponseDTO> getMyMaintenanceBills( Authentication authentication){
        return maintenanceService.getMyMaintenanceBills(authentication.getName());
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN')")
    @PostMapping("/submit")
    public List<MaintenanceResponseDTO> submitBillsForApproval(@Valid @RequestBody MaintenanceBulkRequestDTO maintenanceRequestDTO, Authentication authentication){
        return maintenanceService.submitBillsForApproval(
                maintenanceRequestDTO.getBillMonth(),
                maintenanceRequestDTO.getBillYear(),
                authentication.getName()
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN')")
    @PutMapping("/{billId}/approve")
    public MaintenanceResponseDTO approveMaintenanceBill(@PathVariable Long billId, Authentication authentication){
        return maintenanceService.approveMaintenanceBill(
                billId,
                authentication.getName()
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN')")
    @PutMapping("/{billId}/reject")
    public MaintenanceResponseDTO rejectMaintenanceBill(@PathVariable Long billId, @Valid @RequestBody RejectMaintenanceRequestDTO dto, Authentication authentication){
        return maintenanceService.rejectMaintenanceBill(
                billId,
                authentication.getName(),
                dto.getRejectionReason()
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN')")
    @PutMapping("/{billId}/recalculate")
    public MaintenanceResponseDTO recalculateMaintenanceBill(@PathVariable Long billId){

        return maintenanceService.recalculateRejectedBill(billId);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN')")
    @PutMapping("/{billId}/publish")
    public MaintenanceResponseDTO publishMaintenanceBill(
            @PathVariable Long billId,
            Authentication authentication) {

        return maintenanceService.publishMaintenanceBill(
                billId,
                authentication.getName()
        );
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SOCIETY_ADMIN')")
    @PostMapping("/late-fees/calculate")
    public int calculateLateFees() {
        return maintenanceService.calculateLateFee();
    }

}
