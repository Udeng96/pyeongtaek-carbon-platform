package com.pyeongtaek.carbon.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class SearchResult {
    private String id;
    private String name;
    private String address;
    private String category;
    private double longitude;
    private double latitude;
    private String type; // "place" | "address"
}
