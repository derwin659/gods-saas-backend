package com.gods.saas.domain.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class BarberRestoreRequest {
    @NotEmpty
    private List<@NotNull Long> branchIds;
}