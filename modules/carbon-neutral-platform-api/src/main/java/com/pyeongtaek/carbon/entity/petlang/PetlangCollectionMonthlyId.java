package com.pyeongtaek.carbon.entity.petlang;

import lombok.*;

import java.io.Serializable;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@EqualsAndHashCode
public class PetlangCollectionMonthlyId implements Serializable {
    private String machineCode;
    private String collectionYearMonth;
}
