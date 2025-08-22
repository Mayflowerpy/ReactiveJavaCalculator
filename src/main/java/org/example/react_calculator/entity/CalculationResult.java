package org.example.react_calculator.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class CalculationResult {
    private Long iterNumber;
    private String funcResult;
    private long calcTime;
}