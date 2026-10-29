package com.pyeongtaek.carbon.dto.bems;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ResComplex {

    @JsonProperty("complex_code_pk")
    private String complexCodePk;

    private String name;
    private String addr;
    private String lat;
    private String lon;
    private String area;
}
