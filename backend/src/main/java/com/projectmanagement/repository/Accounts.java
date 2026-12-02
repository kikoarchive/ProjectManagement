package com.projectmanagement.repository;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.projectmanagement.entity.Account;
public interface Accounts extends JpaRepository<Account,Long> { Optional<Account> findByUsername(String username); }
