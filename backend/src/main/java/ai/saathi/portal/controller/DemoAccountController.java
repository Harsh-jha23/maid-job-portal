package ai.saathi.portal.controller;

import jakarta.validation.Valid;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ai.saathi.portal.dto.DemoAccountRequest;
import ai.saathi.portal.dto.DemoAccountResponse;
import ai.saathi.portal.service.DemoAccountService;

@RestController
@Profile("demo")
@RequestMapping("/api/v1/demo/accounts")
public class DemoAccountController {
    private final DemoAccountService demoAccountService;

    public DemoAccountController(DemoAccountService demoAccountService) {
        this.demoAccountService = demoAccountService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DemoAccountResponse create(@Valid @RequestBody DemoAccountRequest request) {
        return demoAccountService.create(request);
    }
}
