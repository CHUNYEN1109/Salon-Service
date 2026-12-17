package com.salon.common;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ApiInfoController {

    public record ApiInfo(String name, String status) {}

    /** Unauthenticated ping used by the frontend shell to show the backend is reachable. */
    @GetMapping("/public/info")
    public ApiInfo info() {
        return new ApiInfo("salon-service", "ok");
    }
}
