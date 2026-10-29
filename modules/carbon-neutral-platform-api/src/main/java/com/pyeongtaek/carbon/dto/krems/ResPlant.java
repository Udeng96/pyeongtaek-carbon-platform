package com.pyeongtaek.carbon.dto.krems;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ResPlant {

    @JsonProperty("plant_seq")
    private Integer plantSeq;

    @JsonProperty("row_num")
    private Integer rowNum;

    @JsonProperty("plant_nm")
    private String plantNm;

    private String addr;

    @JsonProperty("addr_detail")
    private String addrDetail;

    private String latitude;
    private String longitude;
    private String email;

    @JsonProperty("plan_no")
    private String planNo;

    @JsonProperty("energy_src")
    private String energySrc;

    @JsonProperty("energy_type")
    private String energyType;
}
