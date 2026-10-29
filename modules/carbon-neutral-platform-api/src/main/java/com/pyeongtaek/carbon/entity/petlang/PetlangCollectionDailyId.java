package com.pyeongtaek.carbon.entity.petlang;

import lombok.*;

import java.io.Serializable;
import java.time.LocalDate;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@EqualsAndHashCode
public class PetlangCollectionDailyId implements Serializable {
    private String machineCode;
    private LocalDate collectionDate;
}
