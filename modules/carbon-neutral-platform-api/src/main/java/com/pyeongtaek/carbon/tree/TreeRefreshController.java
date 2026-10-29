package com.pyeongtaek.carbon.tree;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/** Manual, authenticated maintenance API. No scheduler or startup import. */
@RestController
@RequestMapping("/api/admin/tree-refresh")
public class TreeRefreshController {
    private final TreeSourceClient source;
    private final TreeRefreshStore store;
    public TreeRefreshController(TreeSourceClient source, TreeRefreshStore store) { this.source=source; this.store=store; }
    @GetMapping("/preview")
    public TreeSourceClient.Snapshot preview() { return source.fetch(); }
    public record ApplyRequest(@Min(2000) @Max(2100) int year, @NotBlank @Pattern(regexp="[0-9a-f]{64}") String digest) {}
    @PostMapping("/apply")
    public TreeRefreshStore.Result apply(@Valid @RequestBody ApplyRequest request) {
        store.checkDestination();
        var snapshot=source.fetch();
        if (snapshot.year()!=request.year() || !snapshot.digest().equals(request.digest()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Source changed; preview again before applying");
        return store.apply(snapshot);
    }
}
