package org.example.ishtirak.server.tariff;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Spring Data repository for TariffMonth (one row per billing month). */
public interface TariffMonthRepository extends JpaRepository<TariffMonth, Integer> {
    /**
     * Lists every tariff.
     *
     * @return all tariffs, newest month first
     */
    List<TariffMonth> findAllByOrderByBillingMonthDesc();

    /**
     * Checks whether a month has a tariff.
     *
     * @param billingMonth first day of the month
     * @return true if a tariff exists for this month
     */
    boolean existsByBillingMonth(LocalDate billingMonth);

    /**
     * Checks whether a month has a tariff other than the given one.
     *
     * @param billingMonth first day of the month
     * @param id           id of the tariff to leave out of the check
     * @return true if another tariff exists for this month
     */
    boolean existsByBillingMonthAndIdNot(LocalDate billingMonth, Integer id);

    /**
     * SELECT ... FOR UPDATE: two billing runs for the same month are serialized.
     *
     * @param month first day of the month
     * @return the tariff of the month, locked until the transaction ends, or empty if the month has none
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TariffMonth t where t.billingMonth = :month")
    Optional<TariffMonth> findForUpdateByBillingMonth(@Param("month") LocalDate month);
}
