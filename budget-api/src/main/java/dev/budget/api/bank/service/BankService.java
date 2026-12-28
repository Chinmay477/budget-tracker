package dev.budget.api.bank.service;

import dev.budget.api.bank.entity.Bank;
import dev.budget.api.bank.repository.BankRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class BankService {

    private final BankRepository bankRepository;

    /**
     * Retrieves a supported bank by its bank code.
     *
     * @param bankCode the code of the bank
     * @return the Bank object if supported
     * @throws ResponseStatusException if the bank is not supported
     */
    public Bank getSupportedBank(String bankCode) {
        return bankRepository.findById(bankCode)
                .filter(Bank::isSupported)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bank not supported"));
    }

    /**
     * Retrieves a list of all supported banks, ordered by name.
     *
     * @return a list of supported Bank objects
     */
    public List<Bank> getSupportedBanks() {
        return bankRepository.findBySupportedTrueOrderByName();
    }

}
