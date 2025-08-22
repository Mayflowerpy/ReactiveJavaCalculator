package org.example.react_calculator.entity;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class DisorderedResult extends CalculationResult {

    private int funcNumber;

    @Override
    public String toString() {
        return String.format("%d, %d, %s, %d", getIterNumber(), funcNumber, getFuncResult(), getCalcTime());
    }

    public DisorderedResult(Long iterNumber, int funcNumber, CalculationResult functionResult) {
        this.funcNumber = funcNumber;
        this.setIterNumber(iterNumber);
        this.setFuncResult(functionResult.getFuncResult());
        this.setCalcTime(functionResult.getCalcTime());
    }
}
