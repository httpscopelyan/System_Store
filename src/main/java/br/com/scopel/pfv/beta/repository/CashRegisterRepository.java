package br.com.scopel.pfv.beta.repository;

import br.com.scopel.pfv.beta.model.CashRegister;
import br.com.scopel.pfv.beta.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CashRegisterRepository extends JpaRepository<CashRegister, Long> {


    Optional<CashRegister> findByOperatorAndStatus(User operator, CashRegister.Status status);

    Optional<CashRegister> findFirstByOperatorAndStatusOrderByClosedAtDesc(User operator, CashRegister.Status status);

    List<CashRegister> findTop20ByOperatorOrderByOpenedAtDesc(User operator);

    Optional<CashRegister> findFirstByOperator_IdInAndStatusOrderByOpenedAtAsc(Collection<Long> operatorIds,
                                                                              CashRegister.Status status);

    List<CashRegister> findTop20ByOperator_IdInOrderByOpenedAtDesc(Collection<Long> operatorIds);

    Optional<CashRegister> findFirstByStatusAndClosedAtNotNullOrderByClosedAtDesc(CashRegister.Status status);
}
