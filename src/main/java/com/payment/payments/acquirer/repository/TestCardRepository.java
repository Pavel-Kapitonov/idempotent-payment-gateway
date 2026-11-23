package com.payment.payments.acquirer.repository;

import com.payment.payments.acquirer.entity.TestCard;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

public interface TestCardRepository extends JpaRepository<TestCard, Long> {
    Optional<TestCard> findByPanHash(String panHash);

    @Modifying
    @Query("update TestCard c set c.balance = c.balance - :amount "
    + "where c.id = :id and c.balance >= :amount")
    int debit(@Param("id") Long id, @Param("amount") long amount);
}
