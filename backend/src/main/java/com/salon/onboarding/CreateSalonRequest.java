package com.salon.onboarding;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateSalonRequest(@NotBlank @Size(max = 200) String name) {
}
