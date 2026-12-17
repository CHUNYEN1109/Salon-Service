package com.salon.staff;

import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class StaffController {

    private final StaffService staffService;

    public StaffController(StaffService staffService) {
        this.staffService = staffService;
    }

    /** The logged-in staff member with their salon and role. */
    @GetMapping("/me")
    public MeResponse me() {
        return staffService.me();
    }

    /** A staff member of the caller's salon. */
    @GetMapping("/staff/{id}")
    public StaffResponse get(@PathVariable UUID id) {
        return staffService.get(id);
    }
}
