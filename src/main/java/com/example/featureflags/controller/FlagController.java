package com.example.featureflags.controller;

import com.example.featureflags.dto.FlagRequest;
import com.example.featureflags.dto.FlagResponse;
import com.example.featureflags.service.FlagService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/flags")
public class FlagController {

    private final FlagService flagService;

    public FlagController(FlagService flagService) {
        this.flagService = flagService;
    }

    @GetMapping
    public List<FlagResponse> list() {
        return flagService.list().stream().map(FlagResponse::from).toList();
    }

    @GetMapping("/{name}")
    public FlagResponse get(@PathVariable String name) {
        return FlagResponse.from(flagService.get(name));
    }

    @PostMapping
    public ResponseEntity<FlagResponse> create(@Valid @RequestBody FlagRequest request) {
        FlagResponse body = FlagResponse.from(flagService.create(request));
        return ResponseEntity.created(URI.create("/api/v1/flags/" + body.name())).body(body);
    }

    @PutMapping("/{name}")
    public FlagResponse update(@PathVariable String name, @Valid @RequestBody FlagRequest request) {
        return FlagResponse.from(flagService.update(name, request));
    }

    @DeleteMapping("/{name}")
    public ResponseEntity<Void> delete(@PathVariable String name) {
        flagService.delete(name);
        return ResponseEntity.noContent().build();
    }
}
