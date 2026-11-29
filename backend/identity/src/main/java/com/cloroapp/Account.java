package com.cloroapp;

import jakarta.persistence.*;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

@Entity
@Table(name = "accounts")
class Account {
    @Id String id;
    String email;
    String displayName;
    String roleName;
    String farms;
    String passwordHash;

    protected Account() {}

    Account(String id, String email, String displayName, String roleName, String farms, String passwordHash) {
        this.id = id;
        this.email = email;
        this.displayName = displayName;
        this.roleName = roleName;
        this.farms = farms;
        this.passwordHash = passwordHash;
    }
}

interface Accounts extends JpaRepository<Account, String> {
    Optional<Account> findByEmail(String email);
}
