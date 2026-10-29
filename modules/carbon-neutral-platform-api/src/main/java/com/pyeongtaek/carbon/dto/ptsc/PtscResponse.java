package com.pyeongtaek.carbon.dto.ptsc;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PtscResponse<T> {

    private String resultCode;
    private String desc;
    private T result;
}
