package dev.budget.api.bank.repository;

import dev.budget.api.bank.entity.Bank;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BankRepository extends JpaRepository<Bank, String> {

    List<Bank> findBySupportedTrueOrderByName();

}
