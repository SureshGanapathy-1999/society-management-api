package com.example.Society.Controller;

import com.example.Society.DTO.AMCRequestDTO;
import com.example.Society.DTO.AMCResponseDTO;
import com.example.Society.Service.AMCService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/amc")
public class AMCController {

    private final AMCService amcService;

    public AMCController(AMCService amcService) {
        this.amcService = amcService;
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AMCResponseDTO create(@Valid @RequestBody AMCRequestDTO request) {
        return amcService.create(request);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @GetMapping
    public List<AMCResponseDTO> getAll(
            @RequestParam(required = false) Long societyId,
            @RequestParam(required = false) Boolean activeOnly) {
        return amcService.getAll(societyId, activeOnly);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @GetMapping("/{id}")
    public AMCResponseDTO getById(@PathVariable Long id) {
        return amcService.getById(id);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @PutMapping("/{id}")
    public AMCResponseDTO update(@PathVariable Long id,
                                 @Valid @RequestBody AMCRequestDTO request) {
        return amcService.update(id, request);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @PatchMapping("/{id}/active")
    public AMCResponseDTO changeActiveStatus(@PathVariable Long id,
                                             @RequestParam boolean active) {
        return amcService.changeActiveStatus(id, active);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        amcService.delete(id);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SOCIETY_ADMIN')")
    @GetMapping("/expiring")
    public List<AMCResponseDTO> expiringWithinDays(
            @RequestParam(defaultValue = "30") int days) {
        return amcService.expiringWithinDays(days);
    }
}
