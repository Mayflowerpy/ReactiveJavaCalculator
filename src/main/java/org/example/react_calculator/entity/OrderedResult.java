package org.example.react_calculator.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class OrderedResult {
    private Long iterNumber;

    private String funcResult1;
    private long calcTime1;
    private long leftOperations1;

    private String funcResult2;
    private long calcTime2;
    private long leftOperations2;

    @Override
    public String toString() {
        return String.format("%d, %s, %d ns, %d, %s, %d ns, %d",
                iterNumber, funcResult1, calcTime1, leftOperations1,
                funcResult2, calcTime2, leftOperations2);
    }

    public OrderedResult(CalculationResult fOne, long leftOperations1,
                         CalculationResult fTwo, long leftOperations2) {
        this.iterNumber = fOne.getIterNumber();
        this.funcResult1 = fOne.getFuncResult();
        this.calcTime1 = fOne.getCalcTime();
        this.leftOperations1 = leftOperations1;
        this.funcResult2 = fTwo.getFuncResult();
        this.calcTime2 = fTwo.getCalcTime();
        this.leftOperations2 = leftOperations2;
    }
}