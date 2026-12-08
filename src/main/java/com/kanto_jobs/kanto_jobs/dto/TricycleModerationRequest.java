package com.kanto_jobs.kanto_jobs.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class TricycleModerationRequest {
    public enum Action { APPROVE, REJECT, SUSPEND, REINSTATE }
    @NotNull private Action action;
    /** Required for REJECT and SUSPEND. */
    @Size(max = 500) private String reason;
}
