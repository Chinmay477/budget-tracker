package dev.budget.api.bank.controller;

import dev.budget.api.bank.dto.BankResponse;
import dev.budget.api.bank.service.BankService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/banks")
@RequiredArgsConstructor
public class BankController {

    private final BankService bankService;

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<BankResponse> getSupportedBanks() {
        return bankService.getSupportedBanks().stream().map(BankResponse::from).toList();
    }

}
