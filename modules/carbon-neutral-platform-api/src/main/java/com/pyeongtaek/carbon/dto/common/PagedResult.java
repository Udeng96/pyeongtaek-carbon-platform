package com.pyeongtaek.carbon.dto.common;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
public class PagedResult<T> {

    @JsonProperty("total_cnt")
    private final int totalCnt;

    private final List<T> list;
}
