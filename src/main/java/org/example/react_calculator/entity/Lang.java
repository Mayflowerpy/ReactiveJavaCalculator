package org.example.react_calculator.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Getter
public enum Lang {
     JS("nashorn"),
     PY("python"),
     UNKNOWN;

     private String engineName;
}
