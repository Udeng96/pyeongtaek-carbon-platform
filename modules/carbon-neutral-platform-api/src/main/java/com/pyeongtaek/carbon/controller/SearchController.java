package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.SearchResult;
import com.pyeongtaek.carbon.service.VWorldSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/search")
@RequiredArgsConstructor
public class SearchController {

    private final VWorldSearchService vWorldSearchService;

    @GetMapping
    public ResponseEntity<List<SearchResult>> search(@RequestParam String query) {
        if (query == null || query.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(vWorldSearchService.search(query));
    }
}
