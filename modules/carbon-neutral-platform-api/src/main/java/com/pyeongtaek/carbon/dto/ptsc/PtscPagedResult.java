package com.pyeongtaek.carbon.dto.ptsc;

import com.pyeongtaek.carbon.dto.common.PagedResult;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.List;

@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PtscPagedResult<T> {

    @JsonProperty("total_cnt")
    private int totalCnt;

    private List<T> list;

    public PagedResult<T> toPagedResult() {
        List<T> items = list != null ? list : Collections.emptyList();
        return new PagedResult<>(totalCnt, items);
    }
}
