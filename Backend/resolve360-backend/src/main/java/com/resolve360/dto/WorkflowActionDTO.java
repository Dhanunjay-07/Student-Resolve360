package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowActionDTO {

    private Action action;

    public enum Action {
        START,
        COMPLETE,
        BLOCK
    }
}
