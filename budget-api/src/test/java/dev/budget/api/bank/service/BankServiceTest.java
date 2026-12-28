package dev.budget.api.bank.service;

import dev.budget.api.bank.entity.Bank;
import dev.budget.api.bank.repository.BankRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BankServiceTest {

    @Mock
    private BankRepository bankRepository;

    // Mocked because banks are only created by the database migration, so Bank has no public constructor
    @Mock
    private Bank bank;

    @InjectMocks
    private BankService bankService;

    @Test
    void getsSupportedBank() {
        when(bank.isSupported()).thenReturn(true);
        when(bankRepository.findById("HDFC")).thenReturn(Optional.of(bank));

        assertThat(bankService.getSupportedBank("HDFC")).isSameAs(bank);
    }

    @Test
    void rejectsUnsupportedBank() {
        when(bank.isSupported()).thenReturn(false);
        when(bankRepository.findById("OTHER")).thenReturn(Optional.of(bank));

        assertBankNotSupported("OTHER");
    }

    @Test
    void rejectsUnknownBank() {
        when(bankRepository.findById("UNKNOWN")).thenReturn(Optional.empty());

        assertBankNotSupported("UNKNOWN");
    }

    @Test
    void getsSupportedBanks() {
        when(bankRepository.findBySupportedTrueOrderByName()).thenReturn(List.of(bank));

        assertThat(bankService.getSupportedBanks()).containsExactly(bank);
    }

    private void assertBankNotSupported(String bankCode) {
        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> bankService.getSupportedBank(bankCode))
                .satisfies(ex -> {
                    assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ex.getReason()).isEqualTo("Bank not supported");
                });
    }
}
